package com.climbe.api.controller;

import com.climbe.api.dto.PropostaResponse;
import com.climbe.api.dto.RecusarPropostaDTO;
import com.climbe.api.model.StatusProposta;
import com.climbe.api.security.EmpresaPrincipal;
import com.climbe.api.security.UsuarioPrincipal;
import com.climbe.api.model.Empresa;
import com.climbe.api.model.Usuario;
import com.climbe.api.service.PropostaService;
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
class PropostaControllerTest {

    @Mock PropostaService propostaService;
    @InjectMocks PropostaController controller;

    MockMvc mockMvc;
    ObjectMapper objectMapper = new ObjectMapper();

    static final PropostaResponse PENDENTE = new PropostaResponse(
        1, "Proposta Q2", "proposta.pdf", StatusProposta.PENDENTE,
        null, LocalDate.now(), 1, "Empresa X", 1, "Admin");

    static final PropostaResponse ATIVADA = new PropostaResponse(
        1, "Proposta Q2", "proposta.pdf", StatusProposta.ATIVADA,
        null, LocalDate.now(), 1, "Empresa X", 1, "Admin");

    static final PropostaResponse EM_ANALISE = new PropostaResponse(
        1, "Proposta Q2", "proposta.pdf", StatusProposta.EM_ANALISE,
        null, LocalDate.now(), 1, "Empresa X", 1, "Admin");

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
        SecurityContextHolder.clearContext();
    }

    // ── Task 8.3: POST multipart (criação) ────────────────────────────────────

    @Test
    void criar_proposta_com_arquivo_retorna_201() throws Exception {
        setFuncionarioContext();
        when(propostaService.criarProposta(anyInt(), anyString(), any(), anyString()))
            .thenReturn(PENDENTE);

        MockMultipartFile arquivo = new MockMultipartFile(
            "arquivo", "proposta.pdf", "application/pdf", "pdf".getBytes());

        mockMvc.perform(multipart("/propostas")
                .file(arquivo)
                .param("empresaId", "1")
                .param("titulo", "Proposta Q2"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("PENDENTE"))
            .andExpect(jsonPath("$.arquivoNome").value("proposta.pdf"));
    }

    // ── Task 8.4: lifecycle endpoints ────────────────────────────────────────

    @Test
    void ativar_retorna_200_com_status_ATIVADA() throws Exception {
        when(propostaService.ativar(1)).thenReturn(ATIVADA);

        mockMvc.perform(patch("/propostas/1/ativar"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("ATIVADA"));
    }

    @Test
    void inativar_retorna_200_com_status_INATIVADA() throws Exception {
        PropostaResponse inativada = new PropostaResponse(1, "Proposta Q2", "proposta.pdf",
            StatusProposta.INATIVADA, null, LocalDate.now(), 1, "Empresa X", 1, "Admin");
        when(propostaService.inativar(1)).thenReturn(inativada);

        mockMvc.perform(patch("/propostas/1/inativar"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("INATIVADA"));
    }

    @Test
    void editar_multipart_retorna_200() throws Exception {
        when(propostaService.editar(eq(1), anyString(), any())).thenReturn(PENDENTE);

        MockMultipartFile arquivo = new MockMultipartFile(
            "arquivo", "nova.pdf", "application/pdf", "pdf".getBytes());

        mockMvc.perform(multipart("/propostas/1")
                .file(arquivo)
                .param("titulo", "Novo Titulo")
                .with(request -> { request.setMethod("PUT"); return request; }))
            .andExpect(status().isOk());
    }

    // ── Task 8.5: client endpoints ────────────────────────────────────────────

    @Test
    void listarMinhaEmpresa_retorna_lista() throws Exception {
        setEmpresaContext(1);
        when(propostaService.listarMinhaEmpresa(1)).thenReturn(List.of(ATIVADA));

        mockMvc.perform(get("/propostas/minha-empresa"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].status").value("ATIVADA"));
    }

    @Test
    void iniciarAnalise_retorna_EM_ANALISE() throws Exception {
        setEmpresaContext(1);
        when(propostaService.iniciarAnalise(1, 1)).thenReturn(EM_ANALISE);

        mockMvc.perform(patch("/propostas/1/iniciar-analise"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("EM_ANALISE"));
    }

    @Test
    void aprovar_retorna_APROVADA() throws Exception {
        setEmpresaContext(1);
        PropostaResponse aprovada = new PropostaResponse(1, "Proposta Q2", "proposta.pdf",
            StatusProposta.APROVADA, null, LocalDate.now(), 1, "Empresa X", 1, "Admin");
        when(propostaService.aprovar(1, 1)).thenReturn(aprovada);

        mockMvc.perform(patch("/propostas/1/aprovar"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("APROVADA"));
    }

    @Test
    void recusar_com_justificativa_retorna_RECUSADA() throws Exception {
        setEmpresaContext(1);
        PropostaResponse recusada = new PropostaResponse(1, "Proposta Q2", "proposta.pdf",
            StatusProposta.RECUSADA, "Valores altos", LocalDate.now(), 1, "Empresa X", 1, "Admin");
        when(propostaService.recusar(eq(1), eq(1), eq("Valores altos"))).thenReturn(recusada);

        mockMvc.perform(patch("/propostas/1/recusar")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new RecusarPropostaDTO("Valores altos"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.justificativaRecusa").value("Valores altos"));
    }

    @Test
    void recusar_sem_justificativa_retorna_RECUSADA() throws Exception {
        setEmpresaContext(1);
        PropostaResponse recusada = new PropostaResponse(1, "Proposta Q2", "proposta.pdf",
            StatusProposta.RECUSADA, null, LocalDate.now(), 1, "Empresa X", 1, "Admin");
        when(propostaService.recusar(eq(1), eq(1), isNull())).thenReturn(recusada);

        mockMvc.perform(patch("/propostas/1/recusar"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("RECUSADA"));
    }

    @Test
    void baixarArquivo_retorna_content_disposition() throws Exception {
        Resource resource = new ByteArrayResource("pdf-bytes".getBytes()) {
            @Override public String getFilename() { return "proposta.pdf"; }
        };
        when(propostaService.servirArquivo(1)).thenReturn(resource);

        mockMvc.perform(get("/propostas/1/arquivo"))
            .andExpect(status().isOk())
            .andExpect(header().string("Content-Disposition", "attachment; filename=\"proposta.pdf\""));
    }

    @Test
    void buscarPorId_retorna_proposta() throws Exception {
        when(propostaService.buscarPorId(1)).thenReturn(PENDENTE);

        mockMvc.perform(get("/propostas/1"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(1));
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private void setFuncionarioContext() {
        Usuario u = new Usuario();
        u.setId(1); u.setEmail("func@climbe.com"); u.setSituacao("ATIVO");
        UsuarioPrincipal principal = new UsuarioPrincipal(u,
            List.of(new SimpleGrantedAuthority("ROLE_FUNCIONARIO")));
        var auth = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    private void setEmpresaContext(int empresaId) {
        Empresa e = new Empresa();
        e.setId(empresaId); e.setEmail("empresa@test.com"); e.setSenhaHash("hash");
        EmpresaPrincipal principal = new EmpresaPrincipal(e);
        var auth = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(auth);
    }
}
