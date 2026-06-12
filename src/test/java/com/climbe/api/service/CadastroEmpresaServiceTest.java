package com.climbe.api.service;

import com.climbe.api.dto.cadastro.AtualizarDadosEmpresaRequest;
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

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CadastroEmpresaServiceTest {

    @Mock CadastroEmpresaRepository cadastroRepository;
    @Mock ContratoRepository contratoRepository;
    @Mock DocumentoRepository documentoRepository;
    @Mock EmpresaRepository empresaRepository;
    @Mock UsuarioRepository usuarioRepository;
    @Mock NotificacaoRepository notificacaoRepository;
    @Mock ArquivoService arquivoService;

    @InjectMocks CadastroEmpresaService service;

    Empresa empresa;
    Proposta proposta;
    Contrato contrato;
    CadastroEmpresa cadastro;
    Usuario funcionario;

    @BeforeEach
    void setUp() {
        empresa = new Empresa();
        empresa.setId(1);
        empresa.setNomeFantasia("Empresa Teste");
        empresa.setStatus(StatusEmpresa.LEAD);

        proposta = new Proposta();
        proposta.setId(10);
        proposta.setEmpresa(empresa);
        proposta.setStatus(StatusProposta.APROVADA);

        contrato = new Contrato();
        contrato.setId(100);
        contrato.setProposta(proposta);
        contrato.setStatus(StatusContrato.APROVADO);

        cadastro = new CadastroEmpresa();
        cadastro.setId(1000);
        cadastro.setContrato(contrato);
        cadastro.setStatus(StatusCadastroEmpresa.PENDENTE_PREENCHIMENTO);
        cadastro.setDataCriacao(LocalDate.now());

        funcionario = new Usuario();
        funcionario.setId(50);
        funcionario.setEmail("func@climbe.com");
        funcionario.setNomeCompleto("Funcionário");
        funcionario.setSituacao("ATIVO");

        lenient().when(cadastroRepository.save(any(CadastroEmpresa.class))).thenAnswer(i -> i.getArgument(0));
        lenient().when(documentoRepository.save(any(Documento.class))).thenAnswer(i -> i.getArgument(0));
        lenient().when(empresaRepository.save(any(Empresa.class))).thenAnswer(i -> i.getArgument(0));
        lenient().when(documentoRepository.findByCadastroEmpresaIdOrderByDataEnvioDesc(anyInt()))
            .thenReturn(List.of());
        lenient().when(usuarioRepository.findAll()).thenReturn(List.of());
        lenient().when(usuarioRepository.findByEmail("func@climbe.com")).thenReturn(Optional.of(funcionario));
    }

    private MultipartFile arquivo() {
        return new MockMultipartFile("arquivo", "doc.pdf", "application/pdf", "pdf".getBytes());
    }

    private Empresa empresaCompleta() {
        empresa.setCnpj("00.000.000/0001-00");
        empresa.setLogradouro("Rua A");
        empresa.setCidade("São Paulo");
        empresa.setUf("SP");
        empresa.setCep("01000-000");
        empresa.setRepresentanteNome("Fulano");
        empresa.setRepresentanteCpf("000.000.000-00");
        return empresa;
    }

    private Documento documento(int id, String validado) {
        Documento d = new Documento();
        d.setId(id);
        d.setCadastroEmpresa(cadastro);
        d.setEmpresa(empresa);
        d.setTipoDocumento("CONTRATO_SOCIAL");
        d.setArquivoPath("uuid.pdf");
        d.setArquivoNome("doc.pdf");
        d.setValidado(validado);
        d.setDataEnvio(LocalDate.now());
        return d;
    }

    // ── 10.2 Abertura ─────────────────────────────────────────────────────────

    @Test
    void abrir_com_contrato_APROVADO_cria_em_PENDENTE_PREENCHIMENTO() {
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        when(cadastroRepository.findByContratoId(100)).thenReturn(Optional.empty());

        var resp = service.abrirSolicitacao(100);

        assertThat(resp.status()).isEqualTo(StatusCadastroEmpresa.PENDENTE_PREENCHIMENTO);
        assertThat(resp.contratoId()).isEqualTo(100);
    }

    @Test
    void abrir_com_contrato_nao_aprovado_lanca_409() {
        contrato.setStatus(StatusContrato.EM_ANALISE);
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));

        assertThatThrownBy(() -> service.abrirSolicitacao(100))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    @Test
    void abrir_segundo_para_mesmo_contrato_lanca_409() {
        when(contratoRepository.findById(100)).thenReturn(Optional.of(contrato));
        when(cadastroRepository.findByContratoId(100)).thenReturn(Optional.of(cadastro));

        assertThatThrownBy(() -> service.abrirSolicitacao(100))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    // ── 10.3 Submissão ────────────────────────────────────────────────────────

    @Test
    void submeter_com_cadastro_e_documento_transita_para_EM_ANALISE() {
        empresaCompleta();
        when(cadastroRepository.findById(1000)).thenReturn(Optional.of(cadastro));
        when(documentoRepository.findByCadastroEmpresaIdOrderByDataEnvioDesc(1000))
            .thenReturn(List.of(documento(200, StatusDocumento.PENDENTE)));

        var resp = service.submeter(1000, 1);

        assertThat(resp.status()).isEqualTo(StatusCadastroEmpresa.EM_ANALISE);
        assertThat(resp.dataSubmissao()).isNotNull();
    }

    @Test
    void submeter_com_cadastro_incompleto_lanca_409() {
        when(cadastroRepository.findById(1000)).thenReturn(Optional.of(cadastro));

        assertThatThrownBy(() -> service.submeter(1000, 1))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    @Test
    void submeter_sem_documentos_lanca_409() {
        empresaCompleta();
        when(cadastroRepository.findById(1000)).thenReturn(Optional.of(cadastro));

        assertThatThrownBy(() -> service.submeter(1000, 1))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    // ── 10.4 Validação de documento ───────────────────────────────────────────

    @Test
    void aprovarDocumento_transita_para_APROVADO() {
        cadastro.setStatus(StatusCadastroEmpresa.EM_ANALISE);
        Documento doc = documento(200, StatusDocumento.PENDENTE);
        when(cadastroRepository.findById(1000)).thenReturn(Optional.of(cadastro));
        when(documentoRepository.findById(200)).thenReturn(Optional.of(doc));

        var resp = service.aprovarDocumento(1000, 200, "func@climbe.com");

        assertThat(resp.validado()).isEqualTo(StatusDocumento.APROVADO);
        assertThat(resp.analistaId()).isEqualTo(50);
    }

    @Test
    void rejeitarDocumento_sem_motivo_lanca_400() {
        cadastro.setStatus(StatusCadastroEmpresa.EM_ANALISE);

        assertThatThrownBy(() -> service.rejeitarDocumento(1000, 200, "", "func@climbe.com"))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(400));
    }

    @Test
    void rejeitarDocumento_com_motivo_transita_para_REJEITADO() {
        cadastro.setStatus(StatusCadastroEmpresa.EM_ANALISE);
        Documento doc = documento(200, StatusDocumento.PENDENTE);
        when(cadastroRepository.findById(1000)).thenReturn(Optional.of(cadastro));
        when(documentoRepository.findById(200)).thenReturn(Optional.of(doc));

        var resp = service.rejeitarDocumento(1000, 200, "Imagem ilegível", "func@climbe.com");

        assertThat(resp.validado()).isEqualTo(StatusDocumento.REJEITADO);
        assertThat(resp.motivoRejeicao()).isEqualTo("Imagem ilegível");
    }

    @Test
    void aprovarDocumento_em_cadastro_PENDENTE_lanca_409() {
        Documento doc = documento(200, StatusDocumento.PENDENTE);
        when(cadastroRepository.findById(1000)).thenReturn(Optional.of(cadastro));

        assertThatThrownBy(() -> service.aprovarDocumento(1000, 200, "func@climbe.com"))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    @Test
    void aprovarDocumento_ja_aprovado_lanca_409() {
        cadastro.setStatus(StatusCadastroEmpresa.EM_ANALISE);
        Documento doc = documento(200, StatusDocumento.APROVADO);
        when(cadastroRepository.findById(1000)).thenReturn(Optional.of(cadastro));
        when(documentoRepository.findById(200)).thenReturn(Optional.of(doc));

        assertThatThrownBy(() -> service.aprovarDocumento(1000, 200, "func@climbe.com"))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    // ── 10.5 Aprovação do cadastro ────────────────────────────────────────────

    @Test
    void aprovarCadastro_com_todos_APROVADO_transita_para_APROVADA_e_ativa_empresa() {
        cadastro.setStatus(StatusCadastroEmpresa.EM_ANALISE);
        when(cadastroRepository.findById(1000)).thenReturn(Optional.of(cadastro));
        when(documentoRepository.findByCadastroEmpresaIdOrderByDataEnvioDesc(1000))
            .thenReturn(List.of(documento(200, StatusDocumento.APROVADO), documento(201, StatusDocumento.APROVADO)));

        var resp = service.aprovarCadastro(1000, "func@climbe.com");

        assertThat(resp.status()).isEqualTo(StatusCadastroEmpresa.APROVADA);
        assertThat(empresa.getStatus()).isEqualTo(StatusEmpresa.ATIVO);
        verify(empresaRepository).save(empresa);
    }

    @Test
    void aprovarCadastro_com_documento_PENDENTE_lanca_409() {
        cadastro.setStatus(StatusCadastroEmpresa.EM_ANALISE);
        when(cadastroRepository.findById(1000)).thenReturn(Optional.of(cadastro));
        when(documentoRepository.findByCadastroEmpresaIdOrderByDataEnvioDesc(1000))
            .thenReturn(List.of(documento(200, StatusDocumento.APROVADO), documento(201, StatusDocumento.PENDENTE)));

        assertThatThrownBy(() -> service.aprovarCadastro(1000, "func@climbe.com"))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    @Test
    void aprovarCadastro_com_documento_REJEITADO_lanca_409() {
        cadastro.setStatus(StatusCadastroEmpresa.EM_ANALISE);
        when(cadastroRepository.findById(1000)).thenReturn(Optional.of(cadastro));
        when(documentoRepository.findByCadastroEmpresaIdOrderByDataEnvioDesc(1000))
            .thenReturn(List.of(documento(200, StatusDocumento.REJEITADO)));

        assertThatThrownBy(() -> service.aprovarCadastro(1000, "func@climbe.com"))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    // ── 10.6 Recusa e reabertura ──────────────────────────────────────────────

    @Test
    void recusarCadastro_com_justificativa_transita_para_RECUSADA() {
        cadastro.setStatus(StatusCadastroEmpresa.EM_ANALISE);
        when(cadastroRepository.findById(1000)).thenReturn(Optional.of(cadastro));

        var resp = service.recusarCadastro(1000, "Dados divergentes", "func@climbe.com");

        assertThat(resp.status()).isEqualTo(StatusCadastroEmpresa.RECUSADA);
        assertThat(resp.justificativaRecusa()).isEqualTo("Dados divergentes");
    }

    @Test
    void recusarCadastro_sem_justificativa_lanca_400() {
        assertThatThrownBy(() -> service.recusarCadastro(1000, "  ", "func@climbe.com"))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(400));
    }

    @Test
    void reabrir_de_RECUSADA_transita_para_PENDENTE_PREENCHIMENTO() {
        cadastro.setStatus(StatusCadastroEmpresa.RECUSADA);
        when(cadastroRepository.findById(1000)).thenReturn(Optional.of(cadastro));

        var resp = service.reabrir(1000, true, 1);

        assertThat(resp.status()).isEqualTo(StatusCadastroEmpresa.PENDENTE_PREENCHIMENTO);
    }

    @Test
    void reabrir_de_APROVADA_lanca_409() {
        cadastro.setStatus(StatusCadastroEmpresa.APROVADA);
        when(cadastroRepository.findById(1000)).thenReturn(Optional.of(cadastro));

        assertThatThrownBy(() -> service.reabrir(1000, false, null))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    // ── 10.7 Envio/remoção de documento ───────────────────────────────────────

    @Test
    void enviarDocumento_cria_em_PENDENTE() throws Exception {
        when(cadastroRepository.findById(1000)).thenReturn(Optional.of(cadastro));
        when(arquivoService.salvar(any())).thenReturn("uuid.pdf");

        var resp = service.enviarDocumento(1000, "CONTRATO_SOCIAL", arquivo(), 1);

        assertThat(resp.validado()).isEqualTo(StatusDocumento.PENDENTE);
        assertThat(resp.tipoDocumento()).isEqualTo("CONTRATO_SOCIAL");
    }

    @Test
    void enviarDocumento_rollback_arquivo_se_persistencia_falhar() throws Exception {
        when(cadastroRepository.findById(1000)).thenReturn(Optional.of(cadastro));
        when(arquivoService.salvar(any())).thenReturn("uuid.pdf");
        when(documentoRepository.save(any())).thenThrow(new RuntimeException("DB down"));

        assertThatThrownBy(() -> service.enviarDocumento(1000, "DOC", arquivo(), 1))
            .isInstanceOf(RuntimeException.class);

        verify(arquivoService).deletar("uuid.pdf");
    }

    @Test
    void removerDocumento_APROVADO_lanca_409() {
        Documento doc = documento(200, StatusDocumento.APROVADO);
        when(cadastroRepository.findById(1000)).thenReturn(Optional.of(cadastro));
        when(documentoRepository.findById(200)).thenReturn(Optional.of(doc));

        assertThatThrownBy(() -> service.removerDocumento(1000, 200, 1))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    @Test
    void removerDocumento_PENDENTE_deleta_arquivo_e_entidade() {
        Documento doc = documento(200, StatusDocumento.PENDENTE);
        when(cadastroRepository.findById(1000)).thenReturn(Optional.of(cadastro));
        when(documentoRepository.findById(200)).thenReturn(Optional.of(doc));

        service.removerDocumento(1000, 200, 1);

        verify(documentoRepository).delete(doc);
        verify(arquivoService).deletar("uuid.pdf");
    }

    // ── 10.8 Autorização: empresa só acessa o próprio ─────────────────────────

    @Test
    void atualizarDadosEmpresa_de_outra_empresa_lanca_403() {
        when(cadastroRepository.findById(1000)).thenReturn(Optional.of(cadastro));

        AtualizarDadosEmpresaRequest req = new AtualizarDadosEmpresaRequest(
            "00.000.000/0001-00", null, null, null, null, null, null, null, null, null);

        assertThatThrownBy(() -> service.atualizarDadosEmpresa(1000, req, 99))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(403));
    }

    @Test
    void submeter_por_empresa_diferente_lanca_403() {
        when(cadastroRepository.findById(1000)).thenReturn(Optional.of(cadastro));

        assertThatThrownBy(() -> service.submeter(1000, 99))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(403));
    }

    @Test
    void atualizarDadosEmpresa_em_cadastro_aprovado_lanca_409() {
        cadastro.setStatus(StatusCadastroEmpresa.APROVADA);
        when(cadastroRepository.findById(1000)).thenReturn(Optional.of(cadastro));

        AtualizarDadosEmpresaRequest req = new AtualizarDadosEmpresaRequest(
            "00.000.000/0001-00", null, null, null, null, null, null, null, null, null);

        assertThatThrownBy(() -> service.atualizarDadosEmpresa(1000, req, 1))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(409));
    }

    @Test
    void atualizarDadosEmpresa_atualiza_campos_em_PENDENTE_PREENCHIMENTO() {
        when(cadastroRepository.findById(1000)).thenReturn(Optional.of(cadastro));

        AtualizarDadosEmpresaRequest req = new AtualizarDadosEmpresaRequest(
            "00.000.000/0001-00", "Rua A", "10", "Centro", "São Paulo", "SP", "01000-000",
            "(11) 9999-9999", "Fulano", "000.000.000-00");

        service.atualizarDadosEmpresa(1000, req, 1);

        assertThat(empresa.getCnpj()).isEqualTo("00.000.000/0001-00");
        assertThat(empresa.getRepresentanteNome()).isEqualTo("Fulano");
        verify(empresaRepository).save(empresa);
    }
}
