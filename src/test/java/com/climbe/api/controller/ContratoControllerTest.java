package com.climbe.api.controller;

import com.climbe.api.dto.contrato.AdicionarMembroEquipeRequest;
import com.climbe.api.dto.contrato.ContratoResponse;
import com.climbe.api.dto.contrato.DesignarResponsavelRequest;
import com.climbe.api.dto.contrato.EquipeContratoResponse;
import com.climbe.api.dto.contrato.MembroContratoResponse;
import com.climbe.api.dto.contrato.RecusarContratoRequest;
import com.climbe.api.model.Empresa;
import com.climbe.api.model.StatusContrato;
import com.climbe.api.security.EmpresaPrincipal;
import com.climbe.api.service.ContratoService;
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
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class ContratoControllerTest {

    @Mock ContratoService contratoService;
    @InjectMocks ContratoController controller;

    MockMvc mockMvc;
    ObjectMapper objectMapper = new ObjectMapper();

    static ContratoResponse contrato(String status) {
        return new ContratoResponse(
            1, status, LocalDate.now(), LocalDate.now().plusMonths(6),
            new BigDecimal("10000.00"), "contrato.pdf", null, LocalDate.now(),
            10, "Proposta Q2", 1, "Empresa X",
            new MembroContratoResponse(5, "Responsável"), List.of());
    }

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
        SecurityContextHolder.clearContext();
    }

    // ── Climbe: criação ───────────────────────────────────────────────────────

    @Test
    void criar_contrato_com_documento_retorna_201() throws Exception {
        when(contratoService.criarContrato(anyInt(), any(), any(), any(), any()))
            .thenReturn(contrato(StatusContrato.RASCUNHO));

        MockMultipartFile documento = new MockMultipartFile(
            "documento", "contrato.pdf", "application/pdf", "pdf".getBytes());

        mockMvc.perform(multipart("/contratos")
                .file(documento)
                .param("propostaId", "10")
                .param("dataInicio", "2026-06-01")
                .param("dataFim", "2026-12-01")
                .param("valor", "10000.00"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("RASCUNHO"))
            .andExpect(jsonPath("$.propostaId").value(10));
    }

    // ── Climbe: ciclo de vida e designação ────────────────────────────────────

    @Test
    void enviar_retorna_200_com_status_ENVIADO() throws Exception {
        when(contratoService.enviar(1)).thenReturn(contrato(StatusContrato.ENVIADO));

        mockMvc.perform(patch("/contratos/1/enviar"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("ENVIADO"));
    }

    @Test
    void cancelar_retorna_200_com_status_CANCELADO() throws Exception {
        when(contratoService.cancelar(1)).thenReturn(contrato(StatusContrato.CANCELADO));

        mockMvc.perform(patch("/contratos/1/cancelar"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("CANCELADO"));
    }

    @Test
    void designarResponsavel_retorna_200() throws Exception {
        when(contratoService.designarResponsavel(1, 5)).thenReturn(contrato(StatusContrato.RASCUNHO));

        mockMvc.perform(put("/contratos/1/responsavel")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new DesignarResponsavelRequest(5))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.profissionalResponsavel.usuarioId").value(5));
    }

    @Test
    void adicionarMembroEquipe_retorna_200() throws Exception {
        when(contratoService.adicionarMembroEquipe(1, 7)).thenReturn(contrato(StatusContrato.RASCUNHO));

        mockMvc.perform(post("/contratos/1/equipe")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new AdicionarMembroEquipeRequest(7))))
            .andExpect(status().isOk());
    }

    @Test
    void removerMembroEquipe_retorna_200() throws Exception {
        when(contratoService.removerMembroEquipe(1, 7)).thenReturn(contrato(StatusContrato.RASCUNHO));

        mockMvc.perform(delete("/contratos/1/equipe/7"))
            .andExpect(status().isOk());
    }

    @Test
    void consultarEquipe_retorna_responsavel_e_equipe() throws Exception {
        when(contratoService.consultarEquipe(1)).thenReturn(new EquipeContratoResponse(
            new MembroContratoResponse(5, "Responsável"),
            List.of(new MembroContratoResponse(7, "Membro"))));

        mockMvc.perform(get("/contratos/1/equipe"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.profissionalResponsavel.usuarioId").value(5))
            .andExpect(jsonPath("$.equipe[0].usuarioId").value(7));
    }

    // ── Empresa cliente: análise e aceite ─────────────────────────────────────

    @Test
    void listarMinhaEmpresa_retorna_lista() throws Exception {
        setEmpresaContext(1);
        when(contratoService.listarMinhaEmpresa(1)).thenReturn(List.of(contrato(StatusContrato.ENVIADO)));

        mockMvc.perform(get("/contratos/minha-empresa"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].status").value("ENVIADO"));
    }

    @Test
    void iniciarAnalise_retorna_EM_ANALISE() throws Exception {
        setEmpresaContext(1);
        when(contratoService.iniciarAnalise(1, 1)).thenReturn(contrato(StatusContrato.EM_ANALISE));

        mockMvc.perform(patch("/contratos/1/iniciar-analise"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("EM_ANALISE"));
    }

    @Test
    void aprovar_retorna_APROVADO() throws Exception {
        setEmpresaContext(1);
        when(contratoService.aprovar(1, 1)).thenReturn(contrato(StatusContrato.APROVADO));

        mockMvc.perform(patch("/contratos/1/aprovar"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("APROVADO"));
    }

    @Test
    void recusar_com_justificativa_retorna_RECUSADO() throws Exception {
        setEmpresaContext(1);
        ContratoResponse recusado = new ContratoResponse(
            1, StatusContrato.RECUSADO, LocalDate.now(), LocalDate.now(),
            new BigDecimal("10000.00"), "contrato.pdf", "Prazo inviável", LocalDate.now(),
            10, "Proposta Q2", 1, "Empresa X", null, List.of());
        when(contratoService.recusar(eq(1), eq(1), eq("Prazo inviável"))).thenReturn(recusado);

        mockMvc.perform(patch("/contratos/1/recusar")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new RecusarContratoRequest("Prazo inviável"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.justificativaRecusa").value("Prazo inviável"));
    }

    @Test
    void recusar_sem_justificativa_retorna_RECUSADO() throws Exception {
        setEmpresaContext(1);
        when(contratoService.recusar(eq(1), eq(1), isNull())).thenReturn(contrato(StatusContrato.RECUSADO));

        mockMvc.perform(patch("/contratos/1/recusar"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("RECUSADO"));
    }

    @Test
    void baixarDocumento_retorna_content_disposition() throws Exception {
        Resource resource = new ByteArrayResource("pdf-bytes".getBytes()) {
            @Override public String getFilename() { return "contrato.pdf"; }
        };
        when(contratoService.servirDocumento(1)).thenReturn(resource);

        mockMvc.perform(get("/contratos/1/documento"))
            .andExpect(status().isOk())
            .andExpect(header().string("Content-Disposition", "attachment; filename=\"contrato.pdf\""));
    }

    @Test
    void buscarPorId_retorna_contrato() throws Exception {
        when(contratoService.buscarPorId(1)).thenReturn(contrato(StatusContrato.ENVIADO));

        mockMvc.perform(get("/contratos/1"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(1));
    }

    private void setEmpresaContext(int empresaId) {
        Empresa e = new Empresa();
        e.setId(empresaId); e.setEmail("empresa@test.com"); e.setSenhaHash("hash");
        EmpresaPrincipal principal = new EmpresaPrincipal(e);
        var auth = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(auth);
    }
}
