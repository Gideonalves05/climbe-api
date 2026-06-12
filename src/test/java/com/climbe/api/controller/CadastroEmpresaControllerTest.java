package com.climbe.api.controller;

import com.climbe.api.dto.cadastro.AtualizarDadosEmpresaRequest;
import com.climbe.api.dto.cadastro.CadastroEmpresaResponse;
import com.climbe.api.dto.cadastro.CriarCadastroRequest;
import com.climbe.api.dto.cadastro.DocumentoResponse;
import com.climbe.api.dto.cadastro.RecusarCadastroRequest;
import com.climbe.api.dto.cadastro.RejeitarDocumentoRequest;
import com.climbe.api.model.*;
import com.climbe.api.security.EmpresaPrincipal;
import com.climbe.api.security.UsuarioPrincipal;
import com.climbe.api.service.CadastroEmpresaService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class CadastroEmpresaControllerTest {

    @Mock CadastroEmpresaService cadastroService;
    @InjectMocks CadastroEmpresaController controller;

    MockMvc mockMvc;
    ObjectMapper objectMapper = new ObjectMapper();

    static CadastroEmpresaResponse cadastro(String status) {
        return new CadastroEmpresaResponse(
            1, status, LocalDate.now(), null, null, null, null, null,
            100, 1, "Empresa X", List.of());
    }

    static DocumentoResponse documento(String validado) {
        return new DocumentoResponse(
            200, "CONTRATO_SOCIAL", "doc.pdf", validado, null,
            LocalDate.now(), null, null, null);
    }

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
        SecurityContextHolder.clearContext();
    }

    // ── Climbe: abertura ──────────────────────────────────────────────────────

    @Test
    void abrir_retorna_201_com_PENDENTE_PREENCHIMENTO() throws Exception {
        when(cadastroService.abrirSolicitacao(100))
            .thenReturn(cadastro(StatusCadastroEmpresa.PENDENTE_PREENCHIMENTO));

        mockMvc.perform(post("/cadastros-empresa")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new CriarCadastroRequest(100))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("PENDENTE_PREENCHIMENTO"))
            .andExpect(jsonPath("$.contratoId").value(100));
    }

    // ── Empresa cliente: dados e documentos ───────────────────────────────────

    @Test
    void atualizarDados_retorna_200() throws Exception {
        setEmpresaContext(1);
        when(cadastroService.atualizarDadosEmpresa(eq(1), any(), eq(1)))
            .thenReturn(cadastro(StatusCadastroEmpresa.PENDENTE_PREENCHIMENTO));

        AtualizarDadosEmpresaRequest req = new AtualizarDadosEmpresaRequest(
            "00.000.000/0001-00", null, null, null, null, null, null, null, "Fulano", null);

        mockMvc.perform(patch("/cadastros-empresa/1/dados")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
            .andExpect(status().isOk());
    }

    @Test
    void enviarDocumento_retorna_201() throws Exception {
        setEmpresaContext(1);
        when(cadastroService.enviarDocumento(eq(1), eq("CONTRATO_SOCIAL"), any(), eq(1)))
            .thenReturn(documento(StatusDocumento.PENDENTE));

        MockMultipartFile arquivo = new MockMultipartFile(
            "arquivo", "doc.pdf", "application/pdf", "pdf".getBytes());

        mockMvc.perform(multipart("/cadastros-empresa/1/documentos")
                .file(arquivo)
                .param("tipoDocumento", "CONTRATO_SOCIAL"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.validado").value("PENDENTE"));
    }

    @Test
    void removerDocumento_retorna_204() throws Exception {
        setEmpresaContext(1);

        mockMvc.perform(delete("/cadastros-empresa/1/documentos/200"))
            .andExpect(status().isNoContent());

        verify(cadastroService).removerDocumento(1, 200, 1);
    }

    @Test
    void submeter_retorna_EM_ANALISE() throws Exception {
        setEmpresaContext(1);
        when(cadastroService.submeter(1, 1)).thenReturn(cadastro(StatusCadastroEmpresa.EM_ANALISE));

        mockMvc.perform(patch("/cadastros-empresa/1/submeter"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("EM_ANALISE"));
    }

    // ── Climbe: validação ─────────────────────────────────────────────────────

    @Test
    void aprovarDocumento_retorna_200() throws Exception {
        setFuncionarioContext();
        when(cadastroService.aprovarDocumento(eq(1), eq(200), eq("func@climbe.com")))
            .thenReturn(documento(StatusDocumento.APROVADO));

        mockMvc.perform(patch("/cadastros-empresa/1/documentos/200/aprovar"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.validado").value("APROVADO"));
    }

    @Test
    void rejeitarDocumento_com_motivo_retorna_200() throws Exception {
        setFuncionarioContext();
        DocumentoResponse rejeitado = new DocumentoResponse(
            200, "CONTRATO_SOCIAL", "doc.pdf", StatusDocumento.REJEITADO,
            "Ilegível", LocalDate.now(), LocalDate.now(), 50, "Funcionário");
        when(cadastroService.rejeitarDocumento(eq(1), eq(200), eq("Ilegível"), eq("func@climbe.com")))
            .thenReturn(rejeitado);

        mockMvc.perform(patch("/cadastros-empresa/1/documentos/200/rejeitar")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new RejeitarDocumentoRequest("Ilegível"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.motivoRejeicao").value("Ilegível"));
    }

    @Test
    void aprovarCadastro_retorna_APROVADA() throws Exception {
        setFuncionarioContext();
        when(cadastroService.aprovarCadastro(1, "func@climbe.com"))
            .thenReturn(cadastro(StatusCadastroEmpresa.APROVADA));

        mockMvc.perform(patch("/cadastros-empresa/1/aprovar"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("APROVADA"));
    }

    @Test
    void recusarCadastro_com_justificativa_retorna_RECUSADA() throws Exception {
        setFuncionarioContext();
        CadastroEmpresaResponse recusada = new CadastroEmpresaResponse(
            1, StatusCadastroEmpresa.RECUSADA, LocalDate.now(), null, LocalDate.now(),
            "Dados divergentes", 50, "Funcionário", 100, 1, "Empresa X", List.of());
        when(cadastroService.recusarCadastro(eq(1), eq("Dados divergentes"), eq("func@climbe.com")))
            .thenReturn(recusada);

        mockMvc.perform(patch("/cadastros-empresa/1/recusar")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new RecusarCadastroRequest("Dados divergentes"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.justificativaRecusa").value("Dados divergentes"));
    }

    // ── Download ──────────────────────────────────────────────────────────────

    @Test
    void baixarArquivoDocumento_retorna_content_disposition() throws Exception {
        Resource resource = new ByteArrayResource("pdf-bytes".getBytes()) {
            @Override public String getFilename() { return "doc.pdf"; }
        };
        when(cadastroService.servirArquivoDocumento(1, 200)).thenReturn(resource);

        mockMvc.perform(get("/cadastros-empresa/1/documentos/200/arquivo"))
            .andExpect(status().isOk())
            .andExpect(header().string("Content-Disposition", "attachment; filename=\"doc.pdf\""));
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private void setEmpresaContext(int empresaId) {
        Empresa e = new Empresa();
        e.setId(empresaId); e.setEmail("empresa@test.com"); e.setSenhaHash("hash");
        EmpresaPrincipal principal = new EmpresaPrincipal(e);
        var auth = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    private void setFuncionarioContext() {
        Usuario u = new Usuario();
        u.setId(50); u.setEmail("func@climbe.com"); u.setSituacao("ATIVO");
        u.setNomeCompleto("Funcionário");
        UsuarioPrincipal principal = new UsuarioPrincipal(u,
            List.of(new SimpleGrantedAuthority("ROLE_FUNCIONARIO")));
        var auth = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(auth);
    }
}
