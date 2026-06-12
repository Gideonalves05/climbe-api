package com.climbe.api.service;

import com.climbe.api.dto.projeto.AgendarReuniaoProjetoRequest;
import com.climbe.api.dto.projeto.AtualizarReuniaoProjetoRequest;
import com.climbe.api.dto.projeto.ReuniaoAcompanhamentoResponse;
import com.climbe.api.model.*;
import com.climbe.api.repository.ContratoRepository;
import com.climbe.api.repository.NotificacaoRepository;
import com.climbe.api.repository.ReuniaoRepository;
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
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProjetoReuniaoServiceTest {

    @Mock ReuniaoRepository reuniaoRepository;
    @Mock ContratoRepository contratoRepository;
    @Mock UsuarioRepository usuarioRepository;
    @Mock NotificacaoRepository notificacaoRepository;

    @InjectMocks ProjetoReuniaoService service;

    Empresa empresa;
    Contrato contrato;
    Usuario responsavel;
    Usuario membroEquipe;
    Reuniao reuniao;

    @BeforeEach
    void setUp() {
        empresa = new Empresa();
        empresa.setId(1);
        empresa.setNomeFantasia("Empresa Fantasia");
        Proposta proposta = new Proposta();
        proposta.setEmpresa(empresa);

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
        contrato.setProfissionalResponsavel(responsavel);
        contrato.setEquipe(new ArrayList<>(List.of(membroEquipe)));
        contrato.setDataConfirmacao(LocalDate.now());
        contrato.setElencoFinalizadoEm(LocalDateTime.now());
        contrato.setDataLiberacaoFerramentas(LocalDateTime.now());

        reuniao = new Reuniao();
        reuniao.setId(900);
        reuniao.setContrato(contrato);
        reuniao.setEmpresa(empresa);
        reuniao.setTitulo("Status #1");
        reuniao.setData(LocalDate.now().plusDays(5));
        reuniao.setHora(LocalTime.of(14, 0));
        reuniao.setStatus("AGENDADA");
        reuniao.setParticipantes(new ArrayList<>());

        lenient().when(reuniaoRepository.save(any(Reuniao.class))).thenAnswer(i -> {
            Reuniao r = i.getArgument(0);
            if (r.getId() == null) r.setId(900);
            return r;
        });
    }

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    // ── agendar ───────────────────────────────────────────────────────────────

    @Test
    void agendar_sucesso_contratoLiberado_notificaTodos() {
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        AgendarReuniaoProjetoRequest req = new AgendarReuniaoProjetoRequest(
            "Kickoff", LocalDate.now().plusDays(2), LocalTime.of(10, 30),
            true, "Sede Climbe", "Pauta livre", List.of(51));
        when(usuarioRepository.findAllById(List.of(51))).thenReturn(List.of(membroEquipe));

        ReuniaoAcompanhamentoResponse resp = service.agendar(100, req, adminAuth());

        assertThat(resp.contratoId()).isEqualTo(100);
        assertThat(resp.status()).isEqualTo("AGENDADA");
        // empresa + responsável + 1 membro equipe (dedupe entre equipe e participantes)
        verify(notificacaoRepository, times(3)).save(any(Notificacao.class));
    }

    @Test
    void agendar_falha_contratoNaoLiberado_409() {
        contrato.setDataLiberacaoFerramentas(null);
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        AgendarReuniaoProjetoRequest req = req(LocalDate.now().plusDays(1));

        assertThatThrownBy(() -> service.agendar(100, req, adminAuth()))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    @Test
    void agendar_falha_dataNoPassado_400() {
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        AgendarReuniaoProjetoRequest req = req(LocalDate.now().minusDays(1));

        assertThatThrownBy(() -> service.agendar(100, req, adminAuth()))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(400));
    }

    @Test
    void agendar_falha_participanteInexistente_404() {
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        when(usuarioRepository.findAllById(List.of(51, 999))).thenReturn(List.of(membroEquipe));
        AgendarReuniaoProjetoRequest req = new AgendarReuniaoProjetoRequest(
            "x", LocalDate.now().plusDays(2), LocalTime.of(9, 0),
            null, null, null, List.of(51, 999));

        assertThatThrownBy(() -> service.agendar(100, req, adminAuth()))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(404));
    }

    @Test
    void agendar_falha_funcionarioForaDaEquipe_403() {
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        AgendarReuniaoProjetoRequest req = req(LocalDate.now().plusDays(1));

        assertThatThrownBy(() -> service.agendar(100, req, usuarioAuth(999, "ROLE_FUNCIONARIO")))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(403));
    }

    // ── listar ────────────────────────────────────────────────────────────────

    @Test
    void listar_funcionarioEquipeVeTodas() {
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        when(reuniaoRepository.findByContratoIdOrderByDataDescHoraDesc(100))
            .thenReturn(List.of(reuniao));

        List<ReuniaoAcompanhamentoResponse> resp = service.listar(100, usuarioAuth(51, "ROLE_FUNCIONARIO"));
        assertThat(resp).hasSize(1);
    }

    @Test
    void listar_empresaDonaVeTodas() {
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        when(reuniaoRepository.findByContratoIdOrderByDataDescHoraDesc(100))
            .thenReturn(List.of(reuniao));

        List<ReuniaoAcompanhamentoResponse> resp = service.listar(100, empresaAuth(1));
        assertThat(resp).hasSize(1);
    }

    @Test
    void listar_empresaOutroProjeto_403() {
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        assertThatThrownBy(() -> service.listar(100, empresaAuth(2)))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(403));
    }

    @Test
    void listar_projetoNaoLiberado_listaVazia() {
        contrato.setDataLiberacaoFerramentas(null);
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        List<ReuniaoAcompanhamentoResponse> resp = service.listar(100, empresaAuth(1));
        assertThat(resp).isEmpty();
        verify(reuniaoRepository, never()).findByContratoIdOrderByDataDescHoraDesc(any());
    }

    // ── buscar ────────────────────────────────────────────────────────────────

    @Test
    void buscar_sucesso() {
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        when(reuniaoRepository.findByIdAndContratoId(900, 100)).thenReturn(Optional.of(reuniao));

        ReuniaoAcompanhamentoResponse resp = service.buscar(100, 900, adminAuth());
        assertThat(resp.id()).isEqualTo(900);
    }

    @Test
    void buscar_falha_reuniaoForaDoProjeto_404() {
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        when(reuniaoRepository.findByIdAndContratoId(900, 100)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.buscar(100, 900, adminAuth()))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(404));
    }

    // ── atualizar ─────────────────────────────────────────────────────────────

    @Test
    void atualizar_sucesso_dispara_PROJETO_REUNIAO_ATUALIZADA() {
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        when(reuniaoRepository.findByIdAndContratoId(900, 100)).thenReturn(Optional.of(reuniao));
        AtualizarReuniaoProjetoRequest req = new AtualizarReuniaoProjetoRequest(
            "Novo título", LocalDate.now().plusDays(6), LocalTime.of(15, 0), null, null, null, null);

        service.atualizar(100, 900, req, adminAuth());

        // empresa + responsável + equipe = 3 notificações
        verify(notificacaoRepository, times(3)).save(any(Notificacao.class));
    }

    @Test
    void atualizar_semMudancaEfetiva_naoNotifica() {
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        when(reuniaoRepository.findByIdAndContratoId(900, 100)).thenReturn(Optional.of(reuniao));
        AtualizarReuniaoProjetoRequest req = new AtualizarReuniaoProjetoRequest(
            reuniao.getTitulo(), reuniao.getData(), reuniao.getHora(),
            reuniao.getPresencial(), reuniao.getLocal(), reuniao.getPauta(), null);

        service.atualizar(100, 900, req, adminAuth());

        verify(notificacaoRepository, never()).save(any(Notificacao.class));
    }

    @Test
    void atualizar_falha_reuniaoRealizada_409() {
        reuniao.setStatus("REALIZADA");
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        when(reuniaoRepository.findByIdAndContratoId(900, 100)).thenReturn(Optional.of(reuniao));

        assertThatThrownBy(() -> service.atualizar(100, 900,
            new AtualizarReuniaoProjetoRequest("x", null, null, null, null, null, null), adminAuth()))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    @Test
    void atualizar_falha_reuniaoCancelada_409() {
        reuniao.setStatus("CANCELADA");
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        when(reuniaoRepository.findByIdAndContratoId(900, 100)).thenReturn(Optional.of(reuniao));

        assertThatThrownBy(() -> service.atualizar(100, 900,
            new AtualizarReuniaoProjetoRequest("x", null, null, null, null, null, null), adminAuth()))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    @Test
    void atualizar_falha_dataNoPassado_400() {
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        when(reuniaoRepository.findByIdAndContratoId(900, 100)).thenReturn(Optional.of(reuniao));
        AtualizarReuniaoProjetoRequest req = new AtualizarReuniaoProjetoRequest(
            null, LocalDate.now().minusDays(1), null, null, null, null, null);

        assertThatThrownBy(() -> service.atualizar(100, 900, req, adminAuth()))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(400));
    }

    // ── atualizarStatus ───────────────────────────────────────────────────────

    @Test
    void atualizarStatus_AGENDADA_para_REALIZADA_notifica() {
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        when(reuniaoRepository.findByIdAndContratoId(900, 100)).thenReturn(Optional.of(reuniao));

        ReuniaoAcompanhamentoResponse resp = service.atualizarStatus(100, 900, "REALIZADA", adminAuth());
        assertThat(resp.status()).isEqualTo("REALIZADA");
        // empresa + responsável + equipe = 3 (sem participantes para REALIZADA)
        verify(notificacaoRepository, times(3)).save(any(Notificacao.class));
    }

    @Test
    void atualizarStatus_AGENDADA_para_CANCELADA_notifica() {
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        when(reuniaoRepository.findByIdAndContratoId(900, 100)).thenReturn(Optional.of(reuniao));

        service.atualizarStatus(100, 900, "CANCELADA", adminAuth());
        verify(notificacaoRepository, times(3)).save(any(Notificacao.class));
    }

    @Test
    void atualizarStatus_idempotente_naoNotifica() {
        reuniao.setStatus("REALIZADA");
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        when(reuniaoRepository.findByIdAndContratoId(900, 100)).thenReturn(Optional.of(reuniao));

        service.atualizarStatus(100, 900, "REALIZADA", adminAuth());
        verify(notificacaoRepository, never()).save(any(Notificacao.class));
    }

    @Test
    void atualizarStatus_invalido_REALIZADA_para_AGENDADA_409() {
        reuniao.setStatus("REALIZADA");
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        when(reuniaoRepository.findByIdAndContratoId(900, 100)).thenReturn(Optional.of(reuniao));

        assertThatThrownBy(() -> service.atualizarStatus(100, 900, "AGENDADA", adminAuth()))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    @Test
    void atualizarStatus_invalido_CANCELADA_para_REALIZADA_409() {
        reuniao.setStatus("CANCELADA");
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        when(reuniaoRepository.findByIdAndContratoId(900, 100)).thenReturn(Optional.of(reuniao));

        assertThatThrownBy(() -> service.atualizarStatus(100, 900, "REALIZADA", adminAuth()))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    @Test
    void atualizarStatus_statusInvalido_400() {
        assertThatThrownBy(() -> service.atualizarStatus(100, 900, "PENDENTE", adminAuth()))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(400));
    }

    // ── Gatings de projeto encerrado (Tópico 8) ───────────────────────────────

    @Test
    void agendar_falha_quandoProjetoEncerrado_409() {
        contrato.setDataEncerramento(LocalDateTime.now());
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        assertThatThrownBy(() -> service.agendar(100, req(LocalDate.now().plusDays(1)), adminAuth()))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> {
                ResponseStatusException ex = (ResponseStatusException) e;
                assertThat(ex.getStatusCode().value()).isEqualTo(409);
                assertThat(ex.getReason()).contains("projeto-encerrado");
            });
    }

    @Test
    void atualizar_falha_quandoProjetoEncerrado_409() {
        contrato.setDataEncerramento(LocalDateTime.now());
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        assertThatThrownBy(() -> service.atualizar(100, 900,
            new AtualizarReuniaoProjetoRequest("x", null, null, null, null, null, null), adminAuth()))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    @Test
    void atualizarStatus_falha_quandoProjetoEncerrado_409() {
        contrato.setDataEncerramento(LocalDateTime.now());
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        assertThatThrownBy(() -> service.atualizarStatus(100, 900, "REALIZADA", adminAuth()))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    @Test
    void remover_falha_quandoProjetoEncerrado_409() {
        contrato.setDataEncerramento(LocalDateTime.now());
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        assertThatThrownBy(() -> service.remover(100, 900, adminAuth()))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    // ── remover ───────────────────────────────────────────────────────────────

    @Test
    void remover_sucesso_admin_AGENDADA_notifica() {
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        when(reuniaoRepository.findByIdAndContratoId(900, 100)).thenReturn(Optional.of(reuniao));

        service.remover(100, 900, adminAuth());

        verify(reuniaoRepository).delete(reuniao);
        verify(notificacaoRepository, times(3)).save(any(Notificacao.class));
    }

    @Test
    void remover_falha_funcionario_403() {
        assertThatThrownBy(() -> service.remover(100, 900, usuarioAuth(50, "ROLE_FUNCIONARIO")))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(403));
    }

    @Test
    void remover_falha_statusRealizada_409() {
        reuniao.setStatus("REALIZADA");
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        when(reuniaoRepository.findByIdAndContratoId(900, 100)).thenReturn(Optional.of(reuniao));

        assertThatThrownBy(() -> service.remover(100, 900, adminAuth()))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private AgendarReuniaoProjetoRequest req(LocalDate data) {
        return new AgendarReuniaoProjetoRequest("x", data, LocalTime.of(9, 0), null, null, null, null);
    }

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
