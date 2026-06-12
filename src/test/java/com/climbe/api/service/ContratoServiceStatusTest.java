package com.climbe.api.service;

import com.climbe.api.model.*;
import com.climbe.api.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ContratoServiceStatusTest {

    @Mock ContratoRepository contratoRepository;
    @Mock PropostaRepository propostaRepository;
    @Mock UsuarioRepository usuarioRepository;
    @Mock NotificacaoRepository notificacaoRepository;
    @Mock ArquivoService arquivoService;

    @InjectMocks ContratoService contratoService;

    Empresa empresa;
    Proposta proposta;
    Contrato contrato;

    @BeforeEach
    void setUp() {
        empresa = new Empresa();
        empresa.setId(1);
        empresa.setNomeFantasia("Empresa Teste");

        proposta = new Proposta();
        proposta.setId(10);
        proposta.setEmpresa(empresa);
        proposta.setTitulo("Proposta Q2");
        proposta.setStatus(StatusProposta.APROVADA);

        contrato = new Contrato();
        contrato.setId(100);
        contrato.setProposta(proposta);
        contrato.setArquivoPath("uuid.pdf");
        contrato.setArquivoNome("contrato.pdf");
        contrato.setDataCriacao(LocalDate.now());

        lenient().when(contratoRepository.save(any(Contrato.class))).thenAnswer(i -> i.getArgument(0));
        lenient().when(usuarioRepository.findAll()).thenReturn(List.of());
    }

    private MultipartFile documento() {
        return new MockMultipartFile("documento", "contrato.pdf", "application/pdf", "pdf".getBytes());
    }

    // ── 9.2 Criação ───────────────────────────────────────────────────────────

    @Test
    void criar_contrato_de_proposta_APROVADA_retorna_RASCUNHO() throws Exception {
        when(propostaRepository.findById(10)).thenReturn(Optional.of(proposta));
        when(contratoRepository.findByPropostaId(10)).thenReturn(Optional.empty());
        when(arquivoService.salvar(any())).thenReturn("uuid.pdf");

        var resp = contratoService.criarContrato(10, LocalDate.now(), LocalDate.now().plusMonths(6),
            new BigDecimal("10000.00"), documento());

        assertThat(resp.status()).isEqualTo(StatusContrato.RASCUNHO);
        assertThat(resp.propostaId()).isEqualTo(10);
    }

    @Test
    void criar_contrato_de_proposta_nao_aprovada_lanca_409() {
        proposta.setStatus(StatusProposta.EM_ANALISE);
        when(propostaRepository.findById(10)).thenReturn(Optional.of(proposta));

        assertThatThrownBy(() -> contratoService.criarContrato(10, LocalDate.now(), LocalDate.now(),
                BigDecimal.ONE, documento()))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    @Test
    void criar_segundo_contrato_para_mesma_proposta_lanca_409() {
        when(propostaRepository.findById(10)).thenReturn(Optional.of(proposta));
        when(contratoRepository.findByPropostaId(10)).thenReturn(Optional.of(contrato));

        assertThatThrownBy(() -> contratoService.criarContrato(10, LocalDate.now(), LocalDate.now(),
                BigDecimal.ONE, documento()))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    // ── 9.4 Envio ─────────────────────────────────────────────────────────────

    @Test
    void enviar_contrato_completo_transita_para_ENVIADO() {
        contrato.setStatus(StatusContrato.RASCUNHO);
        contrato.setProfissionalResponsavel(usuario(5));
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        var resp = contratoService.enviar(100);

        assertThat(resp.status()).isEqualTo(StatusContrato.ENVIADO);
    }

    @Test
    void enviar_sem_profissional_responsavel_lanca_409() {
        contrato.setStatus(StatusContrato.RASCUNHO);
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        assertThatThrownBy(() -> contratoService.enviar(100))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    @Test
    void enviar_sem_documento_lanca_409() {
        contrato.setStatus(StatusContrato.RASCUNHO);
        contrato.setProfissionalResponsavel(usuario(5));
        contrato.setArquivoPath(null);
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        assertThatThrownBy(() -> contratoService.enviar(100))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    @Test
    void enviar_contrato_fora_de_RASCUNHO_lanca_409() {
        contrato.setStatus(StatusContrato.EM_ANALISE);
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        assertThatThrownBy(() -> contratoService.enviar(100))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    // ── 9.1 Cancelamento ──────────────────────────────────────────────────────

    @Test
    void cancelar_contrato_RASCUNHO_transita_para_CANCELADO() {
        contrato.setStatus(StatusContrato.RASCUNHO);
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        var resp = contratoService.cancelar(100);

        assertThat(resp.status()).isEqualTo(StatusContrato.CANCELADO);
    }

    @Test
    void cancelar_contrato_APROVADO_lanca_409() {
        contrato.setStatus(StatusContrato.APROVADO);
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        assertThatThrownBy(() -> contratoService.cancelar(100))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    // ── 9.1 Transições da empresa cliente ─────────────────────────────────────

    @Test
    void iniciarAnalise_de_ENVIADO_transita_para_EM_ANALISE() {
        contrato.setStatus(StatusContrato.ENVIADO);
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        var resp = contratoService.iniciarAnalise(100, 1);

        assertThat(resp.status()).isEqualTo(StatusContrato.EM_ANALISE);
    }

    @Test
    void iniciarAnalise_de_RASCUNHO_lanca_409() {
        contrato.setStatus(StatusContrato.RASCUNHO);
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        assertThatThrownBy(() -> contratoService.iniciarAnalise(100, 1))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    @Test
    void aprovar_de_EM_ANALISE_transita_para_APROVADO() {
        contrato.setStatus(StatusContrato.EM_ANALISE);
        contrato.setProfissionalResponsavel(usuario(5));
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        var resp = contratoService.aprovar(100, 1);

        assertThat(resp.status()).isEqualTo(StatusContrato.APROVADO);
    }

    @Test
    void aprovar_de_ENVIADO_lanca_409() {
        contrato.setStatus(StatusContrato.ENVIADO);
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        assertThatThrownBy(() -> contratoService.aprovar(100, 1))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    @Test
    void recusar_de_EM_ANALISE_transita_para_RECUSADO_com_justificativa() {
        contrato.setStatus(StatusContrato.EM_ANALISE);
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        var resp = contratoService.recusar(100, 1, "Prazo inviável");

        assertThat(resp.status()).isEqualTo(StatusContrato.RECUSADO);
        assertThat(resp.justificativaRecusa()).isEqualTo("Prazo inviável");
    }

    @Test
    void recusar_de_APROVADO_lanca_409() {
        contrato.setStatus(StatusContrato.APROVADO);
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        assertThatThrownBy(() -> contratoService.recusar(100, 1, null))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    // ── 9.6 Autorização: empresa cliente só acessa contratos próprios ─────────

    @Test
    void iniciarAnalise_lanca_403_se_empresa_diferente() {
        contrato.setStatus(StatusContrato.ENVIADO);
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        assertThatThrownBy(() -> contratoService.iniciarAnalise(100, 99))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(403));
    }

    @Test
    void aprovar_lanca_403_se_empresa_diferente() {
        contrato.setStatus(StatusContrato.EM_ANALISE);
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        assertThatThrownBy(() -> contratoService.aprovar(100, 99))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(403));
    }

    // ── 9.3 Designação de equipe ──────────────────────────────────────────────

    @Test
    void designarResponsavel_em_RASCUNHO_define_o_profissional() {
        contrato.setStatus(StatusContrato.RASCUNHO);
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        when(usuarioRepository.findById(5)).thenReturn(Optional.of(usuario(5)));

        var resp = contratoService.designarResponsavel(100, 5);

        assertThat(resp.profissionalResponsavel().usuarioId()).isEqualTo(5);
    }

    @Test
    void designarResponsavel_com_usuario_inexistente_lanca_404() {
        contrato.setStatus(StatusContrato.RASCUNHO);
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        when(usuarioRepository.findById(5)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> contratoService.designarResponsavel(100, 5))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(404));
    }

    @Test
    void designarResponsavel_em_contrato_ENVIADO_lanca_409() {
        contrato.setStatus(StatusContrato.ENVIADO);
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        assertThatThrownBy(() -> contratoService.designarResponsavel(100, 5))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    @Test
    void adicionarMembroEquipe_em_RASCUNHO_inclui_profissional() {
        contrato.setStatus(StatusContrato.RASCUNHO);
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        when(usuarioRepository.findById(7)).thenReturn(Optional.of(usuario(7)));

        var resp = contratoService.adicionarMembroEquipe(100, 7);

        assertThat(resp.equipe()).extracting(m -> m.usuarioId()).containsExactly(7);
    }

    @Test
    void adicionarMembroEquipe_duplicado_lanca_409() {
        contrato.setStatus(StatusContrato.RASCUNHO);
        contrato.getEquipe().add(usuario(7));
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        when(usuarioRepository.findById(7)).thenReturn(Optional.of(usuario(7)));

        assertThatThrownBy(() -> contratoService.adicionarMembroEquipe(100, 7))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    @Test
    void adicionarMembroEquipe_em_contrato_APROVADO_lanca_409() {
        contrato.setStatus(StatusContrato.APROVADO);
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        assertThatThrownBy(() -> contratoService.adicionarMembroEquipe(100, 7))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    @Test
    void removerMembroEquipe_em_RASCUNHO_remove_profissional() {
        contrato.setStatus(StatusContrato.RASCUNHO);
        contrato.getEquipe().add(usuario(7));
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        var resp = contratoService.removerMembroEquipe(100, 7);

        assertThat(resp.equipe()).isEmpty();
    }

    // ── 9.1 Edição ────────────────────────────────────────────────────────────

    @Test
    void editar_contrato_RECUSADO_retorna_para_RASCUNHO() {
        contrato.setStatus(StatusContrato.RECUSADO);
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        var resp = contratoService.editar(100, LocalDate.now(), LocalDate.now(),
            new BigDecimal("5000.00"), null);

        assertThat(resp.status()).isEqualTo(StatusContrato.RASCUNHO);
        assertThat(resp.valor()).isEqualByComparingTo("5000.00");
    }

    @Test
    void editar_contrato_ENVIADO_lanca_409() {
        contrato.setStatus(StatusContrato.ENVIADO);
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        assertThatThrownBy(() -> contratoService.editar(100, null, null, null, null))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    // ── 9.6 Empresa cliente não enxerga contratos RASCUNHO/CANCELADO ──────────

    @Test
    void listarMinhaEmpresa_filtra_apenas_statuses_visiveis() {
        org.mockito.ArgumentCaptor<List<String>> captor = org.mockito.ArgumentCaptor.forClass(List.class);
        when(contratoRepository.findByPropostaEmpresaIdAndStatusInOrderByDataCriacaoDesc(eq(1), captor.capture()))
            .thenReturn(List.of());

        contratoService.listarMinhaEmpresa(1);

        assertThat(captor.getValue())
            .doesNotContain(StatusContrato.RASCUNHO, StatusContrato.CANCELADO)
            .containsExactlyInAnyOrder(StatusContrato.ENVIADO, StatusContrato.EM_ANALISE,
                StatusContrato.APROVADO, StatusContrato.RECUSADO);
    }

    private Usuario usuario(int id) {
        Usuario u = new Usuario();
        u.setId(id);
        u.setNomeCompleto("Profissional " + id);
        return u;
    }
}
