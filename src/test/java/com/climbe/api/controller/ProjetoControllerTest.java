package com.climbe.api.controller;

import com.climbe.api.dto.projeto.AjustarPrazoRequest;
import com.climbe.api.dto.projeto.ConfirmarCadastroRequest;
import com.climbe.api.dto.projeto.EmpresaResumoResponse;
import com.climbe.api.dto.projeto.MembroResumoResponse;
import com.climbe.api.dto.projeto.ProjetoResponse;
import com.climbe.api.dto.projeto.PropostaResumoResponse;
import com.climbe.api.model.Empresa;
import com.climbe.api.model.Usuario;
import com.climbe.api.security.EmpresaPrincipal;
import com.climbe.api.security.UsuarioPrincipal;
import com.climbe.api.service.PlanilhaBackupService;
import com.climbe.api.service.PlanilhaService;
import com.climbe.api.service.ProjetoReuniaoService;
import com.climbe.api.service.ProjetoService;
import com.climbe.api.service.RelatorioService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class ProjetoControllerTest {

    @Mock ProjetoService projetoService;
    @Mock PlanilhaService planilhaService;
    @Mock PlanilhaBackupService planilhaBackupService;
    @Mock ProjetoReuniaoService projetoReuniaoService;
    @Mock RelatorioService relatorioService;
    @InjectMocks ProjetoController controller;

    MockMvc mockMvc;
    ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
        objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    static ProjetoResponse projeto(Integer contratoId, LocalDate prazo) {
        return new ProjetoResponse(
            contratoId, "APROVADO", null, null, LocalDate.now(), prazo, null, null, BigDecimal.TEN,
            "contrato.pdf",
            new PropostaResumoResponse(10, "Proposta X", "proposta.pdf"),
            new EmpresaResumoResponse(1, "Empresa LTDA", "Empresa Fantasia", "00.000.000/0001-00"),
            null,
            new MembroResumoResponse(50, "Responsável"),
            List.of(new MembroResumoResponse(51, "Membro")),
            List.of(),
            null,
            List.of(),
            null,
            null
        );
    }

    @Test
    void confirmar_retorna_200_comProjeto() throws Exception {
        LocalDate prazo = LocalDate.now().plusDays(30);
        when(projetoService.confirmar(eq(100), any())).thenReturn(projeto(100, prazo));

        mockMvc.perform(patch("/projetos/100/confirmar")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new ConfirmarCadastroRequest(null))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.contratoId").value(100));
    }

    @Test
    void confirmar_semBody_aceita() throws Exception {
        LocalDate prazo = LocalDate.now().plusDays(30);
        when(projetoService.confirmar(eq(100), any())).thenReturn(projeto(100, prazo));

        mockMvc.perform(patch("/projetos/100/confirmar"))
            .andExpect(status().isOk());

        verify(projetoService).confirmar(100, null);
    }

    @Test
    void ajustarPrazo_retorna_200_comNovoPrazo() throws Exception {
        LocalDate novo = LocalDate.now().plusDays(60);
        when(projetoService.ajustarPrazo(eq(100), eq(novo))).thenReturn(projeto(100, novo));

        mockMvc.perform(patch("/projetos/100/prazo")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new AjustarPrazoRequest(novo))))
            .andExpect(status().isOk());
    }

    @Test
    void listarMinhaEmpresa_retorna_200() throws Exception {
        setEmpresaContext(1);
        when(projetoService.listarMinhaEmpresa(1))
            .thenReturn(List.of(projeto(100, LocalDate.now().plusDays(30))));

        mockMvc.perform(get("/projetos/minha-empresa"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].contratoId").value(100));
    }

    @Test
    void listarMinhaEquipe_retorna_200() throws Exception {
        setUsuarioContext(50, "ROLE_FUNCIONARIO");
        when(projetoService.listarMinhaEquipe(50))
            .thenReturn(List.of(projeto(100, LocalDate.now().plusDays(30))));

        mockMvc.perform(get("/projetos/minha-equipe"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].contratoId").value(100));
    }

    @Test
    void listar_climbe_comFiltroEmpresa() throws Exception {
        when(projetoService.listarTodos(3))
            .thenReturn(List.of(projeto(100, LocalDate.now().plusDays(30))));

        mockMvc.perform(get("/projetos").param("empresaId", "3"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].contratoId").value(100));
    }

    @Test
    void buscarPorId_retorna_200() throws Exception {
        when(projetoService.buscarPorId(100))
            .thenReturn(projeto(100, LocalDate.now().plusDays(30)));

        mockMvc.perform(get("/projetos/100"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.contratoId").value(100));
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private void setUsuarioContext(Integer usuarioId, String role) {
        Usuario u = new Usuario();
        u.setId(usuarioId); u.setEmail("u@climbe.com"); u.setSituacao("ATIVO");
        u.setNomeCompleto("Func");
        UsuarioPrincipal principal = new UsuarioPrincipal(u, List.of(new SimpleGrantedAuthority(role)));
        var auth = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    private void setEmpresaContext(Integer empresaId) {
        Empresa e = new Empresa();
        e.setId(empresaId); e.setEmail("e@test.com"); e.setSenhaHash("hash");
        EmpresaPrincipal principal = new EmpresaPrincipal(e);
        var auth = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(auth);
    }
}
