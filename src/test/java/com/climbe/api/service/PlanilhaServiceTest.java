package com.climbe.api.service;

import com.climbe.api.dto.projeto.CriarPlanilhaRequest;
import com.climbe.api.dto.projeto.PlanilhaResumoResponse;
import com.climbe.api.model.*;
import com.climbe.api.repository.ContratoRepository;
import com.climbe.api.repository.PlanilhaBackupRepository;
import com.climbe.api.repository.PlanilhaRepository;
import com.climbe.api.repository.UsuarioRepository;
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
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PlanilhaServiceTest {

    @Mock PlanilhaRepository planilhaRepository;
    @Mock ContratoRepository contratoRepository;
    @Mock PlanilhaBackupRepository planilhaBackupRepository;
    @Mock UsuarioRepository usuarioRepository;

    @InjectMocks PlanilhaService service;

    Empresa empresa;
    Contrato contrato;
    Usuario responsavel;
    Usuario membroEquipe;
    Planilha planilha;

    @BeforeEach
    void setUp() {
        empresa = new Empresa(); empresa.setId(1);
        Proposta proposta = new Proposta(); proposta.setEmpresa(empresa);

        responsavel = new Usuario(); responsavel.setId(50); responsavel.setNomeCompleto("Resp");
        membroEquipe = new Usuario(); membroEquipe.setId(51); membroEquipe.setNomeCompleto("Memb");

        contrato = new Contrato();
        contrato.setId(100);
        contrato.setProposta(proposta);
        contrato.setStatus(StatusContrato.APROVADO);
        contrato.setProfissionalResponsavel(responsavel);
        contrato.setEquipe(new ArrayList<>(List.of(membroEquipe)));
        contrato.setDataConfirmacao(LocalDate.now());

        planilha = new Planilha();
        planilha.setId(300);
        planilha.setNome("Operacional");
        planilha.setUrlGoogleSheets("https://docs.google.com/spreadsheets/d/abc/edit");
        planilha.setContrato(contrato);
        planilha.setBloqueada(true);
        planilha.setDataCriacao(LocalDateTime.now());

        lenient().when(planilhaRepository.save(any(Planilha.class))).thenAnswer(i -> {
            Planilha p = i.getArgument(0); p.setId(p.getId() != null ? p.getId() : 300); return p;
        });
        lenient().when(planilhaBackupRepository.findFirstByPlanilhaIdOrderByDataBackupDesc(anyInt()))
            .thenReturn(Optional.empty());
    }

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void criar_sucesso() {
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        CriarPlanilhaRequest req = new CriarPlanilhaRequest("Nova",
            "https://docs.google.com/spreadsheets/d/xyz/edit");

        PlanilhaResumoResponse resp = service.criar(100, req, null);

        assertThat(resp.nome()).isEqualTo("Nova");
        assertThat(resp.bloqueada()).isTrue();
    }

    @Test
    void criar_falha_contratoNaoConfirmado() {
        contrato.setDataConfirmacao(null);
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        CriarPlanilhaRequest req = new CriarPlanilhaRequest("Nova",
            "https://docs.google.com/spreadsheets/d/xyz/edit");

        assertThatThrownBy(() -> service.criar(100, req, null))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    @Test
    void criar_falha_urlInvalida() {
        CriarPlanilhaRequest req = new CriarPlanilhaRequest("Nova", "https://example.com/foo");

        assertThatThrownBy(() -> service.criar(100, req, null))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(400));
    }

    @Test
    void criar_falha_camposObrigatoriosAusentes() {
        assertThatThrownBy(() -> service.criar(100, new CriarPlanilhaRequest(null, "x"), null))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(400));
        assertThatThrownBy(() -> service.criar(100, new CriarPlanilhaRequest("nome", ""), null))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(400));
    }

    @Test
    void listar_funcionarioEquipeVeTodas() {
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        when(planilhaRepository.findByContratoIdOrderByDataCriacaoAsc(100))
            .thenReturn(List.of(planilha));
        Authentication auth = usuarioAuth(51, "ROLE_FUNCIONARIO");

        List<PlanilhaResumoResponse> resp = service.listar(100, auth);
        assertThat(resp).hasSize(1);
    }

    @Test
    void listar_empresaAntesDaLiberacao_listaVazia() {
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        Authentication auth = empresaAuth(1);

        List<PlanilhaResumoResponse> resp = service.listar(100, auth);
        assertThat(resp).isEmpty();
    }

    @Test
    void listar_empresaAposLiberacao_veTodas() {
        contrato.setDataLiberacaoFerramentas(LocalDateTime.now());
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        when(planilhaRepository.findByContratoIdOrderByDataCriacaoAsc(100))
            .thenReturn(List.of(planilha));
        Authentication auth = empresaAuth(1);

        List<PlanilhaResumoResponse> resp = service.listar(100, auth);
        assertThat(resp).hasSize(1);
    }

    @Test
    void listar_empresaOutra_403() {
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        Authentication auth = empresaAuth(2);

        assertThatThrownBy(() -> service.listar(100, auth))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(403));
    }

    @Test
    void listar_funcionarioForaDaEquipe_403() {
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        Authentication auth = usuarioAuth(999, "ROLE_FUNCIONARIO");

        assertThatThrownBy(() -> service.listar(100, auth))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(403));
    }

    @Test
    void remover_sucesso() {
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        when(planilhaRepository.findByIdAndContratoId(300, 100)).thenReturn(Optional.of(planilha));

        service.remover(100, 300);

        verify(planilhaBackupRepository).deleteByPlanilhaId(300);
        verify(planilhaRepository).delete(planilha);
    }

    @Test
    void remover_falha_aposLiberacao() {
        contrato.setDataLiberacaoFerramentas(LocalDateTime.now());
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        when(planilhaRepository.findByIdAndContratoId(300, 100)).thenReturn(Optional.of(planilha));

        assertThatThrownBy(() -> service.remover(100, 300))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    @Test
    void remover_falha_planilhaInexistente() {
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        when(planilhaRepository.findByIdAndContratoId(999, 100)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.remover(100, 999))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(404));
    }

    @Test
    void toResumoResponse_populaUltimoBackup() {
        PlanilhaBackup pb = new PlanilhaBackup();
        pb.setId(99); pb.setStatus("SUCESSO");
        pb.setDataBackup(LocalDateTime.now());
        when(planilhaBackupRepository.findFirstByPlanilhaIdOrderByDataBackupDesc(300))
            .thenReturn(Optional.of(pb));

        PlanilhaResumoResponse resp = service.toResumoResponse(planilha);
        assertThat(resp.ultimoBackupStatus()).isEqualTo("SUCESSO");
        assertThat(resp.ultimoBackupEm()).isNotNull();
    }

    private Authentication usuarioAuth(Integer usuarioId, String role) {
        Usuario u = new Usuario(); u.setId(usuarioId); u.setEmail("u" + usuarioId + "@c.com");
        u.setSituacao("ATIVO"); u.setNomeCompleto("U " + usuarioId);
        UsuarioPrincipal p = new UsuarioPrincipal(u, List.of(new SimpleGrantedAuthority(role)));
        return new UsernamePasswordAuthenticationToken(p, null, p.getAuthorities());
    }

    private Authentication empresaAuth(Integer empresaId) {
        Empresa e = new Empresa(); e.setId(empresaId); e.setEmail("e" + empresaId + "@c.com"); e.setSenhaHash("h");
        EmpresaPrincipal p = new EmpresaPrincipal(e);
        return new UsernamePasswordAuthenticationToken(p, null, p.getAuthorities());
    }
}
