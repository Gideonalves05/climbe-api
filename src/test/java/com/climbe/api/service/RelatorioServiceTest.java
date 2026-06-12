package com.climbe.api.service;

import com.climbe.api.dto.projeto.GerarRelatorioRequest;
import com.climbe.api.dto.projeto.RelatorioResponse;
import com.climbe.api.dto.projeto.RelatorioResumoResponse;
import com.climbe.api.model.*;
import com.climbe.api.repository.ContratoRepository;
import com.climbe.api.repository.NotificacaoRepository;
import com.climbe.api.repository.PlanilhaBackupRepository;
import com.climbe.api.repository.PlanilhaRepository;
import com.climbe.api.repository.RelatorioRepository;
import com.climbe.api.repository.ReuniaoRepository;
import com.climbe.api.repository.UsuarioRepository;
import com.climbe.api.security.EmpresaPrincipal;
import com.climbe.api.security.UsuarioPrincipal;
import com.climbe.api.service.relatorio.PdfRelatorioGenerator;
import com.climbe.api.service.relatorio.RelatorioStorage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RelatorioServiceTest {

    @Mock RelatorioRepository relatorioRepository;
    @Mock ContratoRepository contratoRepository;
    @Mock PlanilhaRepository planilhaRepository;
    @Mock PlanilhaBackupRepository planilhaBackupRepository;
    @Mock ReuniaoRepository reuniaoRepository;
    @Mock UsuarioRepository usuarioRepository;
    @Mock PdfRelatorioGenerator pdfGenerator;
    @Mock RelatorioStorage storage;
    @Mock NotificacaoRepository notificacaoRepository;

    @InjectMocks RelatorioService service;

    Empresa empresa;
    Contrato contrato;
    Usuario responsavel;
    Usuario membro;
    Relatorio relatorio;

    @BeforeEach
    void setUp() throws IOException {
        empresa = new Empresa();
        empresa.setId(1); empresa.setRazaoSocial("E LTDA"); empresa.setCnpj("00.000/0001");
        empresa.setNomeFantasia("Fant");
        Proposta proposta = new Proposta();
        proposta.setEmpresa(empresa); proposta.setTitulo("Projeto X");

        responsavel = new Usuario();
        responsavel.setId(50); responsavel.setNomeCompleto("Resp"); responsavel.setSituacao("ATIVO");
        membro = new Usuario();
        membro.setId(51); membro.setNomeCompleto("Memb"); membro.setSituacao("ATIVO");

        contrato = new Contrato();
        contrato.setId(100); contrato.setProposta(proposta);
        contrato.setStatus(StatusContrato.APROVADO);
        contrato.setProfissionalResponsavel(responsavel);
        contrato.setEquipe(new ArrayList<>(List.of(membro)));
        contrato.setDataConfirmacao(LocalDate.now().minusDays(30));
        contrato.setDataLiberacaoFerramentas(LocalDateTime.now().minusDays(20));

        relatorio = new Relatorio();
        relatorio.setId(500); relatorio.setContrato(contrato); relatorio.setVersao(1);
        relatorio.setUrlPdf("100/v1.pdf"); relatorio.setDataCriacao(LocalDateTime.now().minusDays(1));

        lenient().when(relatorioRepository.save(any(Relatorio.class))).thenAnswer(i -> {
            Relatorio r = i.getArgument(0);
            if (r.getId() == null) r.setId(500);
            return r;
        });
        lenient().when(pdfGenerator.gerar(any())).thenReturn("%PDF-1.4 ok".getBytes());
        lenient().when(storage.salvar(anyInt(), anyInt(), any())).thenReturn("100/v1.pdf");
        lenient().when(reuniaoRepository.findByContratoIdOrderByDataDescHoraDesc(anyInt())).thenReturn(List.of());
        lenient().when(planilhaRepository.findByContratoIdOrderByDataCriacaoAsc(anyInt())).thenReturn(List.of());
    }

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    // ── gerar ─────────────────────────────────────────────────────────────────

    @Test
    void gerar_primeiraVez_persisteVersao1_notificaEquipe() throws IOException {
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        when(relatorioRepository.findByContratoId(100)).thenReturn(Optional.empty());

        RelatorioService.GeracaoResultado r = service.gerar(100,
            new GerarRelatorioRequest("ok"), adminAuth());

        assertThat(r.primeiraGeracao()).isTrue();
        assertThat(r.response().versao()).isEqualTo(1);
        // responsável + 1 membro = 2 notificações (sem empresa)
        verify(notificacaoRepository, times(2)).save(any(Notificacao.class));
    }

    @Test
    void gerar_segundaVez_incrementaVersao_preservaApresentadoEm() throws IOException {
        LocalDateTime apresentado = LocalDateTime.now().minusDays(2);
        relatorio.setApresentadoEm(apresentado);
        relatorio.setAnaliseConsolidada("antiga");
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        when(relatorioRepository.findByContratoId(100)).thenReturn(Optional.of(relatorio));
        when(storage.salvar(eq(100), eq(2), any())).thenReturn("100/v2.pdf");

        RelatorioService.GeracaoResultado r = service.gerar(100,
            new GerarRelatorioRequest("nova"), adminAuth());

        assertThat(r.primeiraGeracao()).isFalse();
        assertThat(r.response().versao()).isEqualTo(2);
        assertThat(r.response().apresentadoEm()).isEqualTo(apresentado);
    }

    @Test
    void gerar_falhaNoStorage_naoPersisteRelatorio_500() throws IOException {
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        when(relatorioRepository.findByContratoId(100)).thenReturn(Optional.empty());
        when(storage.salvar(anyInt(), anyInt(), any())).thenThrow(new IOException("disk full"));

        assertThatThrownBy(() -> service.gerar(100, new GerarRelatorioRequest("ok"), adminAuth()))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> {
                ResponseStatusException ex = (ResponseStatusException) e;
                assertThat(ex.getStatusCode().value()).isEqualTo(500);
                assertThat(ex.getReason()).contains("falha-na-geracao-do-pdf");
            });
        verify(relatorioRepository, never()).save(any());
    }

    @Test
    void gerar_falha_contratoNaoLiberado_409() {
        contrato.setDataLiberacaoFerramentas(null);
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        assertThatThrownBy(() -> service.gerar(100, new GerarRelatorioRequest("ok"), adminAuth()))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    @Test
    void gerar_falha_projetoEncerrado_409() {
        contrato.setDataEncerramento(LocalDateTime.now());
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        assertThatThrownBy(() -> service.gerar(100, new GerarRelatorioRequest("ok"), adminAuth()))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    @Test
    void gerar_falha_empresa_403() {
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        assertThatThrownBy(() -> service.gerar(100, new GerarRelatorioRequest("ok"), empresaAuth(1)))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(403));
    }

    @Test
    void gerar_falha_funcionarioForaDaEquipe_403() {
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        assertThatThrownBy(() -> service.gerar(100, new GerarRelatorioRequest("ok"),
            usuarioAuth(999, "ROLE_FUNCIONARIO")))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(403));
    }

    // ── obter ─────────────────────────────────────────────────────────────────

    @Test
    void obter_funcionarioVeRascunho() {
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        when(relatorioRepository.findByContratoId(100)).thenReturn(Optional.of(relatorio));

        RelatorioResponse resp = service.obter(100, usuarioAuth(50, "ROLE_FUNCIONARIO"));
        assertThat(resp.id()).isEqualTo(500);
    }

    @Test
    void obter_empresaVeApresentado() {
        relatorio.setApresentadoEm(LocalDateTime.now());
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        when(relatorioRepository.findByContratoId(100)).thenReturn(Optional.of(relatorio));

        RelatorioResponse resp = service.obter(100, empresaAuth(1));
        assertThat(resp.apresentadoEm()).isNotNull();
    }

    @Test
    void obter_empresaPreApresentacao_403() {
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        when(relatorioRepository.findByContratoId(100)).thenReturn(Optional.of(relatorio));

        assertThatThrownBy(() -> service.obter(100, empresaAuth(1)))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(403));
    }

    @Test
    void obter_relatorioNaoGerado_404() {
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        when(relatorioRepository.findByContratoId(100)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.obter(100, adminAuth()))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(404));
    }

    // ── apresentar ────────────────────────────────────────────────────────────

    @Test
    void apresentar_sucesso_setaApresentadoEm_notifica() {
        relatorio.setAnaliseConsolidada("preenchida");
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        when(relatorioRepository.findByContratoId(100)).thenReturn(Optional.of(relatorio));

        RelatorioResponse resp = service.apresentar(100, adminAuth());

        assertThat(resp.apresentadoEm()).isNotNull();
        // empresa + responsável + 1 membro
        verify(notificacaoRepository, times(3)).save(any(Notificacao.class));
    }

    @Test
    void apresentar_falha_jaApresentado_409() {
        relatorio.setApresentadoEm(LocalDateTime.now());
        relatorio.setAnaliseConsolidada("preenchida");
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        when(relatorioRepository.findByContratoId(100)).thenReturn(Optional.of(relatorio));

        assertThatThrownBy(() -> service.apresentar(100, adminAuth()))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    @Test
    void apresentar_falha_analiseVazia_409() {
        relatorio.setAnaliseConsolidada("   ");
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        when(relatorioRepository.findByContratoId(100)).thenReturn(Optional.of(relatorio));

        assertThatThrownBy(() -> service.apresentar(100, adminAuth()))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> {
                ResponseStatusException ex = (ResponseStatusException) e;
                assertThat(ex.getStatusCode().value()).isEqualTo(409);
                assertThat(ex.getReason()).contains("analise-consolidada-obrigatoria");
            });
    }

    @Test
    void apresentar_falha_relatorioInexistente_404() {
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        when(relatorioRepository.findByContratoId(100)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.apresentar(100, adminAuth()))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(404));
    }

    // ── resumo para ProjetoResponse ───────────────────────────────────────────

    @Test
    void resumoParaProjeto_sem_relatorio_retornaNull() {
        when(relatorioRepository.findByContratoId(100)).thenReturn(Optional.empty());

        assertThat(service.resumoParaProjeto(100, adminAuth())).isNull();
    }

    @Test
    void resumoParaProjeto_empresaPreApresentacao_retornaNull() {
        when(relatorioRepository.findByContratoId(100)).thenReturn(Optional.of(relatorio));

        assertThat(service.resumoParaProjeto(100, empresaAuth(1))).isNull();
    }

    @Test
    void resumoParaProjeto_empresaPosApresentacao_retornaPopulado() {
        relatorio.setApresentadoEm(LocalDateTime.now());
        when(relatorioRepository.findByContratoId(100)).thenReturn(Optional.of(relatorio));

        RelatorioResumoResponse resumo = service.resumoParaProjeto(100, empresaAuth(1));
        assertThat(resumo).isNotNull();
        assertThat(resumo.urlDownload()).isEqualTo("/projetos/100/relatorio/pdf");
    }

    @Test
    void resumoParaProjeto_funcionarioVeRascunho() {
        when(relatorioRepository.findByContratoId(100)).thenReturn(Optional.of(relatorio));

        RelatorioResumoResponse resumo = service.resumoParaProjeto(100,
            usuarioAuth(50, "ROLE_FUNCIONARIO"));
        assertThat(resumo).isNotNull();
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private Authentication adminAuth() {
        Usuario u = new Usuario();
        u.setId(1); u.setEmail("admin@c.com"); u.setSituacao("ATIVO"); u.setNomeCompleto("Admin");
        UsuarioPrincipal p = new UsuarioPrincipal(u, List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
        return new UsernamePasswordAuthenticationToken(p, null, p.getAuthorities());
    }

    private Authentication usuarioAuth(Integer usuarioId, String role) {
        Usuario u = new Usuario();
        u.setId(usuarioId); u.setEmail("u" + usuarioId + "@c.com");
        u.setSituacao("ATIVO"); u.setNomeCompleto("U " + usuarioId);
        UsuarioPrincipal p = new UsuarioPrincipal(u, List.of(new SimpleGrantedAuthority(role)));
        return new UsernamePasswordAuthenticationToken(p, null, p.getAuthorities());
    }

    private Authentication empresaAuth(Integer empresaId) {
        Empresa e = new Empresa();
        e.setId(empresaId); e.setEmail("e" + empresaId + "@c.com"); e.setSenhaHash("h");
        EmpresaPrincipal p = new EmpresaPrincipal(e);
        return new UsernamePasswordAuthenticationToken(p, null, p.getAuthorities());
    }
}
