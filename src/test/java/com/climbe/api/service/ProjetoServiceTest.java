package com.climbe.api.service;

import com.climbe.api.dto.projeto.FinalizarElencoResponse;
import com.climbe.api.dto.projeto.PlanilhaBackupResponse;
import com.climbe.api.dto.projeto.PlanilhaResumoResponse;
import com.climbe.api.dto.projeto.ProjetoResponse;
import com.climbe.api.model.*;
import com.climbe.api.repository.*;
import com.climbe.api.security.EmpresaPrincipal;
import com.climbe.api.security.UsuarioPrincipal;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProjetoServiceTest {

    @Mock ContratoRepository contratoRepository;
    @Mock CadastroEmpresaRepository cadastroEmpresaRepository;
    @Mock NotificacaoRepository notificacaoRepository;
    @Mock UsuarioRepository usuarioRepository;
    @Mock PlanilhaRepository planilhaRepository;
    @Mock PlanilhaService planilhaService;
    @Mock PlanilhaBackupService planilhaBackupService;
    @Mock ProjetoReuniaoService projetoReuniaoService;
    @Mock RelatorioService relatorioService;

    @InjectMocks ProjetoService service;

    Empresa empresa;
    Proposta proposta;
    Contrato contrato;
    CadastroEmpresa cadastro;
    Usuario responsavel;
    Usuario membroEquipe;

    @BeforeEach
    void setUp() {
        empresa = new Empresa();
        empresa.setId(1);
        empresa.setRazaoSocial("Empresa LTDA");
        empresa.setNomeFantasia("Empresa Fantasia");
        empresa.setCnpj("00.000.000/0001-00");

        proposta = new Proposta();
        proposta.setId(10);
        proposta.setEmpresa(empresa);
        proposta.setTitulo("Proposta X");
        proposta.setArquivoNome("proposta.pdf");

        responsavel = new Usuario();
        responsavel.setId(50);
        responsavel.setNomeCompleto("Responsável");
        responsavel.setSituacao("ATIVO");

        membroEquipe = new Usuario();
        membroEquipe.setId(51);
        membroEquipe.setNomeCompleto("Membro");
        membroEquipe.setSituacao("ATIVO");

        contrato = new Contrato();
        contrato.setId(100);
        contrato.setProposta(proposta);
        contrato.setStatus(StatusContrato.APROVADO);
        contrato.setArquivoNome("contrato.pdf");
        contrato.setProfissionalResponsavel(responsavel);
        contrato.setEquipe(new ArrayList<>(List.of(membroEquipe)));

        cadastro = new CadastroEmpresa();
        cadastro.setId(1000);
        cadastro.setContrato(contrato);
        cadastro.setStatus(StatusCadastroEmpresa.APROVADA);
        cadastro.setDataValidacao(LocalDate.now());

        lenient().when(contratoRepository.save(any(Contrato.class))).thenAnswer(i -> i.getArgument(0));
        lenient().when(cadastroEmpresaRepository.findByContratoId(anyInt())).thenReturn(Optional.of(cadastro));
        lenient().when(planilhaService.listarInterno(anyInt())).thenReturn(List.of());
        lenient().when(planilhaRepository.findByContratoIdOrderByDataCriacaoAsc(anyInt())).thenReturn(List.of());
        lenient().when(projetoReuniaoService.carregarReunioes(anyInt())).thenReturn(List.of());
    }

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    // ── 7.1 / 7.2 confirmar — sucesso ─────────────────────────────────────────

    @Test
    void confirmar_sucesso_calculaPrazoDefault30Dias() {
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        ProjetoResponse resp = service.confirmar(100, null);

        LocalDate hoje = LocalDate.now();
        assertThat(resp.dataConfirmacao()).isEqualTo(hoje);
        assertThat(resp.prazoConclusao()).isEqualTo(hoje.plusDays(30));
        assertThat(resp.contratoId()).isEqualTo(100);
    }

    @Test
    void confirmar_sucesso_respeitaPrazoCustomizado() {
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        LocalDate prazo = LocalDate.now().plusDays(60);

        ProjetoResponse resp = service.confirmar(100, prazo);

        assertThat(resp.prazoConclusao()).isEqualTo(prazo);
        assertThat(resp.dataConfirmacao()).isEqualTo(LocalDate.now());
    }

    // ── 7.3 – 7.6 confirmar — falhas ──────────────────────────────────────────

    @Test
    void confirmar_falha_quandoContratoNaoAprovado() {
        contrato.setStatus(StatusContrato.EM_ANALISE);
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        assertThatThrownBy(() -> service.confirmar(100, null))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    @Test
    void confirmar_falha_quandoCadastroNaoAprovado() {
        cadastro.setStatus(StatusCadastroEmpresa.EM_ANALISE);
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        assertThatThrownBy(() -> service.confirmar(100, null))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    @Test
    void confirmar_falha_quandoCadastroInexistente() {
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        when(cadastroEmpresaRepository.findByContratoId(100)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.confirmar(100, null))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    @Test
    void confirmar_falha_quandoJaConfirmado() {
        contrato.setDataConfirmacao(LocalDate.now().minusDays(1));
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        assertThatThrownBy(() -> service.confirmar(100, null))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    @Test
    void confirmar_falha_quandoPrazoMenorIgualHoje() {
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        assertThatThrownBy(() -> service.confirmar(100, LocalDate.now()))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(400));
    }

    // ── 7.7 notificações ──────────────────────────────────────────────────────

    @Test
    void confirmar_disparaNotificacoes() {
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        service.confirmar(100, null);

        // 1 empresa + 1 responsável + 1 membro da equipe = 3 notificações
        verify(notificacaoRepository, times(3)).save(any(Notificacao.class));
    }

    // ── 7.8 / 7.9 ajustarPrazo ────────────────────────────────────────────────

    @Test
    void ajustarPrazo_sucesso_sobrescreveENotifica() {
        contrato.setDataConfirmacao(LocalDate.now().minusDays(5));
        contrato.setPrazoConclusao(LocalDate.now().plusDays(25));
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        LocalDate novoPrazo = LocalDate.now().plusDays(60);
        ProjetoResponse resp = service.ajustarPrazo(100, novoPrazo);

        assertThat(resp.prazoConclusao()).isEqualTo(novoPrazo);
        verify(notificacaoRepository, times(3)).save(any(Notificacao.class));
    }

    @Test
    void ajustarPrazo_falha_quandoNaoConfirmado() {
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        assertThatThrownBy(() -> service.ajustarPrazo(100, LocalDate.now().plusDays(30)))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    @Test
    void ajustarPrazo_falha_quandoPrazoInvalido() {
        contrato.setDataConfirmacao(LocalDate.now().minusDays(5));
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        assertThatThrownBy(() -> service.ajustarPrazo(100, LocalDate.now().minusDays(10)))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(400));
    }

    @Test
    void ajustarPrazo_falha_quandoPrazoNulo() {
        assertThatThrownBy(() -> service.ajustarPrazo(100, null))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(400));
    }

    // ── 7.10 / 7.11 listagens ─────────────────────────────────────────────────

    @Test
    void listarMinhaEmpresa_filtraPorEmpresaEConfirmados() {
        contrato.setDataConfirmacao(LocalDate.now());
        when(contratoRepository
            .findByDataConfirmacaoIsNotNullAndPropostaEmpresaIdOrderByDataConfirmacaoDesc(1))
            .thenReturn(List.of(contrato));

        List<ProjetoResponse> projetos = service.listarMinhaEmpresa(1);

        assertThat(projetos).hasSize(1);
        assertThat(projetos.get(0).empresa().id()).isEqualTo(1);
    }

    @Test
    void listarMinhaEquipe_combinaResponsavelEEquipeSemDuplicar() {
        contrato.setDataConfirmacao(LocalDate.now());
        Contrato outroContrato = new Contrato();
        outroContrato.setId(200);
        outroContrato.setProposta(proposta);
        outroContrato.setStatus(StatusContrato.APROVADO);
        outroContrato.setDataConfirmacao(LocalDate.now().minusDays(1));
        outroContrato.setEquipe(new ArrayList<>(List.of(responsavel)));

        when(contratoRepository
            .findByDataConfirmacaoIsNotNullAndProfissionalResponsavelIdOrderByDataConfirmacaoDesc(50))
            .thenReturn(List.of(contrato));
        when(contratoRepository.findConfirmadosByEquipeUsuarioId(50))
            .thenReturn(List.of(contrato, outroContrato));

        List<ProjetoResponse> projetos = service.listarMinhaEquipe(50);

        assertThat(projetos).hasSize(2);
        assertThat(projetos.get(0).contratoId()).isEqualTo(100);
        assertThat(projetos.get(1).contratoId()).isEqualTo(200);
    }

    // ── 7.12 buscarPorId — 404 ────────────────────────────────────────────────

    @Test
    void buscarPorId_404_quandoNaoConfirmado() {
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        assertThatThrownBy(() -> service.buscarPorId(100))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(404));
    }

    @Test
    void buscarPorId_404_quandoInexistente() {
        when(contratoRepository.findById(999)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.buscarPorId(999))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(404));
    }

    // ── 7.13 buscarPorId — autorização ────────────────────────────────────────

    @Test
    void buscarPorId_admin_acessaQualquer() {
        contrato.setDataConfirmacao(LocalDate.now());
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        setUsuarioContext(999, "ROLE_ADMIN");

        ProjetoResponse resp = service.buscarPorId(100);
        assertThat(resp.contratoId()).isEqualTo(100);
    }

    @Test
    void buscarPorId_funcionario_naEquipe_acessa() {
        contrato.setDataConfirmacao(LocalDate.now());
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        setUsuarioContext(51, "ROLE_FUNCIONARIO");

        ProjetoResponse resp = service.buscarPorId(100);
        assertThat(resp.contratoId()).isEqualTo(100);
    }

    @Test
    void buscarPorId_funcionario_responsavel_acessa() {
        contrato.setDataConfirmacao(LocalDate.now());
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        setUsuarioContext(50, "ROLE_FUNCIONARIO");

        ProjetoResponse resp = service.buscarPorId(100);
        assertThat(resp.contratoId()).isEqualTo(100);
    }

    @Test
    void buscarPorId_funcionario_foraEquipe_403() {
        contrato.setDataConfirmacao(LocalDate.now());
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        setUsuarioContext(999, "ROLE_FUNCIONARIO");

        assertThatThrownBy(() -> service.buscarPorId(100))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(403));
    }

    @Test
    void buscarPorId_empresa_dona_acessa() {
        contrato.setDataConfirmacao(LocalDate.now());
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        setEmpresaContext(1);

        ProjetoResponse resp = service.buscarPorId(100);
        assertThat(resp.contratoId()).isEqualTo(100);
    }

    @Test
    void buscarPorId_empresa_outra_403() {
        contrato.setDataConfirmacao(LocalDate.now());
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        setEmpresaContext(2);

        assertThatThrownBy(() -> service.buscarPorId(100))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(403));
    }

    // ── Tópico 6: ajustarResponsavelProjeto ──────────────────────────────────

    @Test
    void ajustarResponsavelProjeto_sucesso_eNotifica() {
        contrato.setDataConfirmacao(LocalDate.now().minusDays(1));
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        Usuario novo = new Usuario(); novo.setId(77); novo.setNomeCompleto("Novo");
        when(usuarioRepository.findById(77)).thenReturn(Optional.of(novo));

        ProjetoResponse resp = service.ajustarResponsavelProjeto(100, 77);

        assertThat(resp.profissionalResponsavel().id()).isEqualTo(77);
        verify(notificacaoRepository, times(1)).save(any(Notificacao.class));
    }

    @Test
    void ajustarResponsavelProjeto_falha_quandoElencoFinalizado() {
        contrato.setDataConfirmacao(LocalDate.now().minusDays(2));
        contrato.setElencoFinalizadoEm(LocalDateTime.now().minusHours(1));
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        assertThatThrownBy(() -> service.ajustarResponsavelProjeto(100, 77))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    @Test
    void ajustarResponsavelProjeto_falha_quandoUsuarioInexistente() {
        contrato.setDataConfirmacao(LocalDate.now().minusDays(1));
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        when(usuarioRepository.findById(999)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.ajustarResponsavelProjeto(100, 999))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(404));
    }

    @Test
    void ajustarResponsavelProjeto_falha_quandoContratoNaoConfirmado() {
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        assertThatThrownBy(() -> service.ajustarResponsavelProjeto(100, 77))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    // ── Tópico 6: adicionarMembroProjeto ─────────────────────────────────────

    @Test
    void adicionarMembroProjeto_sucesso_eNotifica() {
        contrato.setDataConfirmacao(LocalDate.now().minusDays(1));
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        Usuario novo = new Usuario(); novo.setId(78); novo.setNomeCompleto("NovoMembro");
        when(usuarioRepository.findById(78)).thenReturn(Optional.of(novo));

        ProjetoResponse resp = service.adicionarMembroProjeto(100, 78);

        assertThat(resp.equipe()).extracting("id").contains(78);
        verify(notificacaoRepository, times(1)).save(any(Notificacao.class));
    }

    @Test
    void adicionarMembroProjeto_falha_quandoJaMembro() {
        contrato.setDataConfirmacao(LocalDate.now().minusDays(1));
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        when(usuarioRepository.findById(51)).thenReturn(Optional.of(membroEquipe));

        assertThatThrownBy(() -> service.adicionarMembroProjeto(100, 51))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    @Test
    void adicionarMembroProjeto_falha_quandoElencoFinalizado() {
        contrato.setDataConfirmacao(LocalDate.now().minusDays(1));
        contrato.setElencoFinalizadoEm(LocalDateTime.now());
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        assertThatThrownBy(() -> service.adicionarMembroProjeto(100, 78))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    // ── Tópico 6: removerMembroProjeto ───────────────────────────────────────

    @Test
    void removerMembroProjeto_sucesso_eNotifica() {
        contrato.setDataConfirmacao(LocalDate.now().minusDays(1));
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        ProjetoResponse resp = service.removerMembroProjeto(100, 51);

        assertThat(resp.equipe()).extracting("id").doesNotContain(51);
        verify(notificacaoRepository, times(1)).save(any(Notificacao.class));
    }

    @Test
    void removerMembroProjeto_falha_quandoNaoMembro() {
        contrato.setDataConfirmacao(LocalDate.now().minusDays(1));
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        assertThatThrownBy(() -> service.removerMembroProjeto(100, 999))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(404));
    }

    @Test
    void removerMembroProjeto_falha_quandoElencoFinalizado() {
        contrato.setDataConfirmacao(LocalDate.now().minusDays(1));
        contrato.setElencoFinalizadoEm(LocalDateTime.now());
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        assertThatThrownBy(() -> service.removerMembroProjeto(100, 51))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    // ── Tópico 6: finalizarElenco ────────────────────────────────────────────

    @Test
    void finalizarElenco_sucesso_disparaBackups_eNotificaTodos() {
        contrato.setDataConfirmacao(LocalDate.now().minusDays(1));
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        Planilha p = new Planilha(); p.setId(300); p.setNome("Operacional");
        p.setUrlGoogleSheets("https://docs.google.com/spreadsheets/d/abc/edit");
        when(planilhaRepository.findByContratoIdOrderByDataCriacaoAsc(100)).thenReturn(List.of(p));

        PlanilhaBackupResponse sucessoResp = new PlanilhaBackupResponse(
            1, "https://docs.google.com/spreadsheets/d/copy", "Operacional [BACKUP ...]",
            "copy", "SUCESSO", null, LocalDateTime.now());
        when(planilhaBackupService.backuparInterno(eq(p), any()))
            .thenReturn(new PlanilhaBackupService.BackupResultado(sucessoResp, true));

        FinalizarElencoResponse resp = service.finalizarElenco(100);

        assertThat(resp.projeto().elencoFinalizadoEm()).isNotNull();
        assertThat(resp.backupsExecutados()).hasSize(1);
        // empresa + responsável + 1 membro = 3
        verify(notificacaoRepository, times(3)).save(any(Notificacao.class));
    }

    @Test
    void finalizarElenco_sucesso_semPlanilhas_backupsExecutadosVazio() {
        contrato.setDataConfirmacao(LocalDate.now().minusDays(1));
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        when(planilhaRepository.findByContratoIdOrderByDataCriacaoAsc(100)).thenReturn(List.of());

        FinalizarElencoResponse resp = service.finalizarElenco(100);

        assertThat(resp.projeto().elencoFinalizadoEm()).isNotNull();
        assertThat(resp.backupsExecutados()).isEmpty();
        verifyNoInteractions(planilhaBackupService);
    }

    @Test
    void finalizarElenco_sucesso_comBackupFALHA_retornaResposta_eRegistraFalha() {
        contrato.setDataConfirmacao(LocalDate.now().minusDays(1));
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        Planilha p = new Planilha(); p.setId(301); p.setNome("Falha");
        when(planilhaRepository.findByContratoIdOrderByDataCriacaoAsc(100)).thenReturn(List.of(p));

        PlanilhaBackupResponse falhaResp = new PlanilhaBackupResponse(
            2, null, "Falha [BACKUP ...]", null, "FALHA", "erro X", LocalDateTime.now());
        when(planilhaBackupService.backuparInterno(eq(p), any()))
            .thenReturn(new PlanilhaBackupService.BackupResultado(falhaResp, false));

        FinalizarElencoResponse resp = service.finalizarElenco(100);

        assertThat(resp.projeto().elencoFinalizadoEm()).isNotNull();
        assertThat(resp.backupsExecutados()).hasSize(1);
        assertThat(resp.backupsExecutados().get(0).status()).isEqualTo("FALHA");
    }

    @Test
    void finalizarElenco_falha_quandoContratoNaoConfirmado() {
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        assertThatThrownBy(() -> service.finalizarElenco(100))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    @Test
    void finalizarElenco_falha_quandoJaFinalizado() {
        contrato.setDataConfirmacao(LocalDate.now().minusDays(1));
        contrato.setElencoFinalizadoEm(LocalDateTime.now().minusHours(1));
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        assertThatThrownBy(() -> service.finalizarElenco(100))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    @Test
    void finalizarElenco_falha_quandoSemResponsavel() {
        contrato.setDataConfirmacao(LocalDate.now().minusDays(1));
        contrato.setProfissionalResponsavel(null);
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        assertThatThrownBy(() -> service.finalizarElenco(100))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    @Test
    void finalizarElenco_falha_quandoEquipeVazia() {
        contrato.setDataConfirmacao(LocalDate.now().minusDays(1));
        contrato.setEquipe(new ArrayList<>());
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        assertThatThrownBy(() -> service.finalizarElenco(100))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    // ── Tópico 6: desbloquearFerramentas ─────────────────────────────────────

    @Test
    void desbloquearFerramentas_sucesso_todasComUltimoSUCESSO() {
        contrato.setDataConfirmacao(LocalDate.now().minusDays(1));
        contrato.setElencoFinalizadoEm(LocalDateTime.now().minusHours(1));
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        Planilha p1 = new Planilha(); p1.setId(400); p1.setBloqueada(true);
        Planilha p2 = new Planilha(); p2.setId(401); p2.setBloqueada(true);
        when(planilhaRepository.findByContratoIdOrderByDataCriacaoAsc(100)).thenReturn(List.of(p1, p2));
        when(planilhaBackupService.ultimoBackupSucesso(400)).thenReturn(true);
        when(planilhaBackupService.ultimoBackupSucesso(401)).thenReturn(true);

        ProjetoResponse resp = service.desbloquearFerramentas(100);

        assertThat(resp.dataLiberacaoFerramentas()).isNotNull();
        assertThat(p1.getBloqueada()).isFalse();
        assertThat(p2.getBloqueada()).isFalse();
        verify(planilhaRepository).saveAll(anyList());
        // empresa + responsável + 1 membro
        verify(notificacaoRepository, times(3)).save(any(Notificacao.class));
    }

    @Test
    void desbloquearFerramentas_sucesso_semPlanilhas_marcaData() {
        contrato.setDataConfirmacao(LocalDate.now().minusDays(1));
        contrato.setElencoFinalizadoEm(LocalDateTime.now().minusHours(1));
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        when(planilhaRepository.findByContratoIdOrderByDataCriacaoAsc(100)).thenReturn(List.of());

        ProjetoResponse resp = service.desbloquearFerramentas(100);

        assertThat(resp.dataLiberacaoFerramentas()).isNotNull();
    }

    @Test
    void desbloquearFerramentas_falha_quandoPlanilhaSemBackup() {
        contrato.setDataConfirmacao(LocalDate.now().minusDays(1));
        contrato.setElencoFinalizadoEm(LocalDateTime.now().minusHours(1));
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        Planilha p = new Planilha(); p.setId(500); p.setNome("Sem Backup");
        when(planilhaRepository.findByContratoIdOrderByDataCriacaoAsc(100)).thenReturn(List.of(p));
        when(planilhaBackupService.ultimoBackupSucesso(500)).thenReturn(false);

        assertThatThrownBy(() -> service.desbloquearFerramentas(100))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    @Test
    void desbloquearFerramentas_falha_quandoElencoNaoFinalizado() {
        contrato.setDataConfirmacao(LocalDate.now().minusDays(1));
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        assertThatThrownBy(() -> service.desbloquearFerramentas(100))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    @Test
    void desbloquearFerramentas_falha_quandoJaLiberado() {
        contrato.setDataConfirmacao(LocalDate.now().minusDays(1));
        contrato.setElencoFinalizadoEm(LocalDateTime.now().minusHours(2));
        contrato.setDataLiberacaoFerramentas(LocalDateTime.now().minusHours(1));
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        assertThatThrownBy(() -> service.desbloquearFerramentas(100))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    // ── toResponse populando planilhas conforme role ─────────────────────────

    @Test
    void toResponse_funcionarioVeAsPlanilhas() {
        contrato.setDataConfirmacao(LocalDate.now());
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        setUsuarioContext(50, "ROLE_FUNCIONARIO");
        when(planilhaService.listarInterno(100)).thenReturn(List.of(
            new PlanilhaResumoResponse(1, "Op", "https://docs.google.com/spreadsheets/d/x", true,
                LocalDateTime.now(), null, null)));

        ProjetoResponse resp = service.buscarPorId(100);
        assertThat(resp.planilhas()).hasSize(1);
    }

    @Test
    void toResponse_empresaPreLiberacao_naoVePlanilhas() {
        contrato.setDataConfirmacao(LocalDate.now());
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        setEmpresaContext(1);

        ProjetoResponse resp = service.buscarPorId(100);
        assertThat(resp.planilhas()).isEmpty();
        verify(planilhaService, never()).listarInterno(100);
    }

    @Test
    void toResponse_empresaPosLiberacao_vePlanilhas() {
        contrato.setDataConfirmacao(LocalDate.now());
        contrato.setDataLiberacaoFerramentas(LocalDateTime.now());
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        setEmpresaContext(1);
        when(planilhaService.listarInterno(100)).thenReturn(List.of(
            new PlanilhaResumoResponse(1, "Op", "https://docs.google.com/spreadsheets/d/x", false,
                LocalDateTime.now(), LocalDateTime.now(), "SUCESSO")));

        ProjetoResponse resp = service.buscarPorId(100);
        assertThat(resp.planilhas()).hasSize(1);
        assertThat(resp.planilhas().get(0).bloqueada()).isFalse();
    }

    // ── toResponse populando reuniões de acompanhamento (Tópico 7) ───────────

    @Test
    void toResponse_populaDataUltimaReuniao_eListaResumida_paraFuncionarioEquipe() {
        contrato.setDataConfirmacao(LocalDate.now());
        contrato.setDataLiberacaoFerramentas(LocalDateTime.now());
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        setUsuarioContext(50, "ROLE_FUNCIONARIO");

        Reuniao r1 = new Reuniao();
        r1.setId(900); r1.setContrato(contrato); r1.setStatus("AGENDADA");
        r1.setData(java.time.LocalDate.now().plusDays(3));
        r1.setHora(java.time.LocalTime.of(10, 0));
        r1.setTitulo("Status #1");
        Reuniao r2 = new Reuniao();
        r2.setId(901); r2.setContrato(contrato); r2.setStatus("REALIZADA");
        r2.setData(java.time.LocalDate.now().minusDays(1));
        r2.setHora(java.time.LocalTime.of(14, 0));
        r2.setTitulo("Kickoff");
        when(projetoReuniaoService.carregarReunioes(100)).thenReturn(List.of(r1, r2));
        when(projetoReuniaoService.toResumo(any())).thenAnswer(i -> {
            Reuniao r = i.getArgument(0);
            return new com.climbe.api.dto.projeto.ReuniaoAcompanhamentoResumoResponse(
                r.getId(), r.getTitulo(), r.getData(), r.getHora(), r.getStatus());
        });
        when(projetoReuniaoService.calcularDataUltimaReuniao(any(), any()))
            .thenReturn(r1.getData().atTime(r1.getHora()));

        ProjetoResponse resp = service.buscarPorId(100);

        assertThat(resp.reunioesAcompanhamento()).hasSize(2);
        assertThat(resp.dataUltimaReuniao()).isEqualTo(r1.getData().atTime(r1.getHora()));
    }

    @Test
    void toResponse_empresaPreLiberacao_reunioesVazias() {
        contrato.setDataConfirmacao(LocalDate.now());
        // dataLiberacaoFerramentas == null
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        setEmpresaContext(1);

        ProjetoResponse resp = service.buscarPorId(100);

        assertThat(resp.reunioesAcompanhamento()).isEmpty();
        assertThat(resp.dataUltimaReuniao()).isNull();
        verify(projetoReuniaoService, never()).carregarReunioes(any());
    }

    @Test
    void toResponse_empresaPosLiberacao_veReunioes() {
        contrato.setDataConfirmacao(LocalDate.now());
        contrato.setDataLiberacaoFerramentas(LocalDateTime.now());
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        setEmpresaContext(1);

        Reuniao r = new Reuniao();
        r.setId(900); r.setContrato(contrato); r.setStatus("REALIZADA");
        r.setData(java.time.LocalDate.now()); r.setHora(java.time.LocalTime.of(9, 0));
        r.setTitulo("Acomp.");
        when(projetoReuniaoService.carregarReunioes(100)).thenReturn(List.of(r));
        when(projetoReuniaoService.toResumo(any())).thenReturn(
            new com.climbe.api.dto.projeto.ReuniaoAcompanhamentoResumoResponse(
                900, "Acomp.", r.getData(), r.getHora(), "REALIZADA"));
        when(projetoReuniaoService.calcularDataUltimaReuniao(any(), any()))
            .thenReturn(r.getData().atTime(r.getHora()));

        ProjetoResponse resp = service.buscarPorId(100);

        assertThat(resp.reunioesAcompanhamento()).hasSize(1);
        assertThat(resp.dataUltimaReuniao()).isNotNull();
    }

    // ── Encerramento (Tópico 8) ──────────────────────────────────────────────

    @Test
    void encerrar_sucesso_admin_relatorioApresentado_marcaDataEStatus_notifica() {
        contrato.setDataLiberacaoFerramentas(LocalDateTime.now().minusDays(10));
        Relatorio rel = new Relatorio();
        rel.setApresentadoEm(LocalDateTime.now());
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        when(relatorioService.buscarRelatorioParaEncerramento(100)).thenReturn(rel);
        setUsuarioContext(1, "ROLE_ADMIN");

        ProjetoResponse resp = service.encerrar(100,
            org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication());

        assertThat(resp.dataEncerramento()).isNotNull();
        assertThat(resp.statusContrato()).isEqualTo("ENCERRADO");
        // empresa + responsável + 1 membro
        verify(notificacaoRepository, times(3)).save(any(Notificacao.class));
    }

    @Test
    void encerrar_falha_funcionario_403() {
        setUsuarioContext(50, "ROLE_FUNCIONARIO");
        var auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        assertThatThrownBy(() -> service.encerrar(100, auth))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(403));
    }

    @Test
    void encerrar_falha_semRelatorio_409() {
        contrato.setDataLiberacaoFerramentas(LocalDateTime.now());
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        when(relatorioService.buscarRelatorioParaEncerramento(100)).thenReturn(null);
        setUsuarioContext(1, "ROLE_ADMIN");
        var auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();

        assertThatThrownBy(() -> service.encerrar(100, auth))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> {
                ResponseStatusException ex = (ResponseStatusException) e;
                assertThat(ex.getStatusCode().value()).isEqualTo(409);
                assertThat(ex.getReason()).contains("relatorio-nao-gerado");
            });
    }

    @Test
    void encerrar_falha_relatorioNaoApresentado_409() {
        contrato.setDataLiberacaoFerramentas(LocalDateTime.now());
        Relatorio rel = new Relatorio();
        rel.setApresentadoEm(null);
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        when(relatorioService.buscarRelatorioParaEncerramento(100)).thenReturn(rel);
        setUsuarioContext(1, "ROLE_ADMIN");
        var auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();

        assertThatThrownBy(() -> service.encerrar(100, auth))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> {
                ResponseStatusException ex = (ResponseStatusException) e;
                assertThat(ex.getStatusCode().value()).isEqualTo(409);
                assertThat(ex.getReason()).contains("relatorio-nao-apresentado");
            });
    }

    @Test
    void encerrar_falha_jaEncerrado_409() {
        contrato.setDataLiberacaoFerramentas(LocalDateTime.now());
        contrato.setDataEncerramento(LocalDateTime.now().minusHours(1));
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        setUsuarioContext(1, "ROLE_ADMIN");
        var auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();

        assertThatThrownBy(() -> service.encerrar(100, auth))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    @Test
    void encerrar_falha_contratoNaoLiberado_409() {
        // dataLiberacaoFerramentas == null
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        setUsuarioContext(1, "ROLE_ADMIN");
        var auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();

        assertThatThrownBy(() -> service.encerrar(100, auth))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    @Test
    void finalizarElenco_falha_quandoProjetoEncerrado_409() {
        contrato.setDataConfirmacao(LocalDate.now());
        contrato.setDataEncerramento(LocalDateTime.now());
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        assertThatThrownBy(() -> service.finalizarElenco(100))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> {
                ResponseStatusException ex = (ResponseStatusException) e;
                assertThat(ex.getStatusCode().value()).isEqualTo(409);
                assertThat(ex.getReason()).contains("projeto-encerrado");
            });
    }

    @Test
    void desbloquearFerramentas_falha_quandoProjetoEncerrado_409() {
        contrato.setElencoFinalizadoEm(LocalDateTime.now());
        contrato.setDataEncerramento(LocalDateTime.now());
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        assertThatThrownBy(() -> service.desbloquearFerramentas(100))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> {
                ResponseStatusException ex = (ResponseStatusException) e;
                assertThat(ex.getStatusCode().value()).isEqualTo(409);
                assertThat(ex.getReason()).contains("projeto-encerrado");
            });
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private void setUsuarioContext(Integer usuarioId, String role) {
        Usuario u = new Usuario();
        u.setId(usuarioId);
        u.setEmail("u" + usuarioId + "@climbe.com");
        u.setSituacao("ATIVO");
        u.setNomeCompleto("User " + usuarioId);
        UsuarioPrincipal principal = new UsuarioPrincipal(u, List.of(new SimpleGrantedAuthority(role)));
        var auth = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    private void setEmpresaContext(Integer empresaId) {
        Empresa e = new Empresa();
        e.setId(empresaId); e.setEmail("e" + empresaId + "@test.com"); e.setSenhaHash("hash");
        EmpresaPrincipal principal = new EmpresaPrincipal(e);
        var auth = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(auth);
    }
}
