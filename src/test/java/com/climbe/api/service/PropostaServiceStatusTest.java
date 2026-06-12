package com.climbe.api.service;

import com.climbe.api.model.*;
import com.climbe.api.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PropostaServiceStatusTest {

    @Mock PropostaRepository propostaRepository;
    @Mock EmpresaRepository empresaRepository;
    @Mock UsuarioRepository usuarioRepository;
    @Mock NotificacaoRepository notificacaoRepository;
    @Mock ArquivoService arquivoService;

    @InjectMocks PropostaService propostaService;

    Empresa empresa;
    Proposta proposta;

    @BeforeEach
    void setUp() {
        empresa = new Empresa();
        empresa.setId(1);
        empresa.setNomeFantasia("Empresa Teste");

        proposta = new Proposta();
        proposta.setId(10);
        proposta.setEmpresa(empresa);
        proposta.setTitulo("Proposta Q2");
        proposta.setArquivoPath("uuid.pdf");
        proposta.setArquivoNome("proposta.pdf");
        proposta.setDataCriacao(LocalDate.now());

        lenient().when(propostaRepository.save(any(Proposta.class))).thenAnswer(i -> i.getArgument(0));
        lenient().when(usuarioRepository.findAll()).thenReturn(List.of());
        lenient().when(usuarioRepository.findByCargoNomeCargoIn(any())).thenReturn(List.of());
    }

    // ── ativar ────────────────────────────────────────────────────────────────

    @Test
    void ativar_de_PENDENTE_transita_para_ATIVADA() {
        proposta.setStatus(StatusProposta.PENDENTE);
        when(propostaRepository.findById(10)).thenReturn(Optional.of(proposta));

        var resp = propostaService.ativar(10);

        assertThat(resp.status()).isEqualTo(StatusProposta.ATIVADA);
    }

    @Test
    void ativar_de_ATIVADA_lanca_409() {
        proposta.setStatus(StatusProposta.ATIVADA);
        when(propostaRepository.findById(10)).thenReturn(Optional.of(proposta));

        assertThatThrownBy(() -> propostaService.ativar(10))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    // ── inativar ──────────────────────────────────────────────────────────────

    @Test
    void inativar_de_PENDENTE_transita_para_INATIVADA() {
        proposta.setStatus(StatusProposta.PENDENTE);
        when(propostaRepository.findById(10)).thenReturn(Optional.of(proposta));

        var resp = propostaService.inativar(10);

        assertThat(resp.status()).isEqualTo(StatusProposta.INATIVADA);
    }

    @Test
    void inativar_de_EM_ANALISE_transita_para_INATIVADA() {
        proposta.setStatus(StatusProposta.EM_ANALISE);
        when(propostaRepository.findById(10)).thenReturn(Optional.of(proposta));

        var resp = propostaService.inativar(10);

        assertThat(resp.status()).isEqualTo(StatusProposta.INATIVADA);
    }

    @Test
    void inativar_de_APROVADA_lanca_409() {
        proposta.setStatus(StatusProposta.APROVADA);
        when(propostaRepository.findById(10)).thenReturn(Optional.of(proposta));

        assertThatThrownBy(() -> propostaService.inativar(10))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    // ── iniciarAnalise ────────────────────────────────────────────────────────

    @Test
    void iniciarAnalise_de_ATIVADA_transita_para_EM_ANALISE() {
        proposta.setStatus(StatusProposta.ATIVADA);
        when(propostaRepository.findById(10)).thenReturn(Optional.of(proposta));

        var resp = propostaService.iniciarAnalise(10, 1);

        assertThat(resp.status()).isEqualTo(StatusProposta.EM_ANALISE);
    }

    @Test
    void iniciarAnalise_lanca_403_se_empresa_diferente() {
        proposta.setStatus(StatusProposta.ATIVADA);
        when(propostaRepository.findById(10)).thenReturn(Optional.of(proposta));

        assertThatThrownBy(() -> propostaService.iniciarAnalise(10, 99))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(403));
    }

    @Test
    void iniciarAnalise_de_PENDENTE_lanca_409() {
        proposta.setStatus(StatusProposta.PENDENTE);
        when(propostaRepository.findById(10)).thenReturn(Optional.of(proposta));

        assertThatThrownBy(() -> propostaService.iniciarAnalise(10, 1))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    // ── aprovar ───────────────────────────────────────────────────────────────

    @Test
    void aprovar_de_EM_ANALISE_transita_para_APROVADA() {
        proposta.setStatus(StatusProposta.EM_ANALISE);
        when(propostaRepository.findById(10)).thenReturn(Optional.of(proposta));

        var resp = propostaService.aprovar(10, 1);

        assertThat(resp.status()).isEqualTo(StatusProposta.APROVADA);
    }

    @Test
    void aprovar_de_ATIVADA_lanca_409() {
        proposta.setStatus(StatusProposta.ATIVADA);
        when(propostaRepository.findById(10)).thenReturn(Optional.of(proposta));

        assertThatThrownBy(() -> propostaService.aprovar(10, 1))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    // ── recusar ───────────────────────────────────────────────────────────────

    @Test
    void recusar_de_EM_ANALISE_transita_para_RECUSADA_com_justificativa() {
        proposta.setStatus(StatusProposta.EM_ANALISE);
        when(propostaRepository.findById(10)).thenReturn(Optional.of(proposta));

        var resp = propostaService.recusar(10, 1, "Valores fora do orçamento");

        assertThat(resp.status()).isEqualTo(StatusProposta.RECUSADA);
        assertThat(resp.justificativaRecusa()).isEqualTo("Valores fora do orçamento");
    }

    @Test
    void recusar_sem_justificativa_deixa_campo_nulo() {
        proposta.setStatus(StatusProposta.EM_ANALISE);
        when(propostaRepository.findById(10)).thenReturn(Optional.of(proposta));

        var resp = propostaService.recusar(10, 1, null);

        assertThat(resp.status()).isEqualTo(StatusProposta.RECUSADA);
        assertThat(resp.justificativaRecusa()).isNull();
    }

    @Test
    void recusar_de_ATIVADA_lanca_409() {
        proposta.setStatus(StatusProposta.ATIVADA);
        when(propostaRepository.findById(10)).thenReturn(Optional.of(proposta));

        assertThatThrownBy(() -> propostaService.recusar(10, 1, null))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    // ── editar ────────────────────────────────────────────────────────────────

    @Test
    void editar_proposta_INATIVADA_retorna_para_PENDENTE() {
        proposta.setStatus(StatusProposta.INATIVADA);
        when(propostaRepository.findById(10)).thenReturn(Optional.of(proposta));

        var resp = propostaService.editar(10, "Novo Titulo", null);

        assertThat(resp.status()).isEqualTo(StatusProposta.PENDENTE);
        assertThat(resp.titulo()).isEqualTo("Novo Titulo");
    }

    @Test
    void editar_proposta_ATIVADA_lanca_409() {
        proposta.setStatus(StatusProposta.ATIVADA);
        when(propostaRepository.findById(10)).thenReturn(Optional.of(proposta));

        assertThatThrownBy(() -> propostaService.editar(10, "Novo Titulo", null))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    // ── listarMinhaEmpresa ────────────────────────────────────────────────────

    @Test
    void listarMinhaEmpresa_filtra_por_empresa_e_statuses_visiveis() {
        Proposta p1 = new Proposta();
        p1.setId(1); p1.setEmpresa(empresa); p1.setStatus(StatusProposta.ATIVADA);
        p1.setDataCriacao(LocalDate.now());

        when(propostaRepository.findByEmpresaIdAndStatusInOrderByDataCriacaoDesc(eq(1), anyList()))
            .thenReturn(List.of(p1));

        var result = propostaService.listarMinhaEmpresa(1);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).status()).isEqualTo(StatusProposta.ATIVADA);
    }
}
