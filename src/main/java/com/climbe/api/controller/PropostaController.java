package com.climbe.api.controller;

import com.climbe.api.dto.PropostaResponse;
import com.climbe.api.dto.RecusarPropostaDTO;
import com.climbe.api.service.PropostaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/propostas")
@Tag(name = "Propostas", description = "Ciclo de vida da proposta comercial")
@SecurityRequirement(name = "Bearer")
public class PropostaController {

    private final PropostaService propostaService;

    public PropostaController(PropostaService propostaService) {
        this.propostaService = propostaService;
    }

    // ── Climbe: criação e listagem ────────────────────────────────────────────

    @Operation(
        summary = "Criar proposta comercial",
        description = "Cria proposta com arquivo (multipart/form-data). Notifica automaticamente os administradores.",
        responses = {
            @ApiResponse(responseCode = "201", description = "Proposta criada com status PENDENTE",
                content = @Content(schema = @Schema(implementation = PropostaResponse.class))),
            @ApiResponse(responseCode = "404", description = "Empresa não encontrada", content = @Content),
            @ApiResponse(responseCode = "400", description = "Arquivo não fornecido", content = @Content),
            @ApiResponse(responseCode = "403", description = "Acesso negado", content = @Content)
        }
    )
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO')")
    public ResponseEntity<PropostaResponse> criar(
            @RequestParam Integer empresaId,
            @RequestParam String titulo,
            @RequestPart MultipartFile arquivo) {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        return ResponseEntity.status(201).body(propostaService.criarProposta(empresaId, titulo, arquivo, email));
    }

    @Operation(summary = "Listar propostas (Climbe)",
        description = "Filtra por empresa com `?empresaId=`. Sem filtro retorna todas, ordenadas por data desc.")
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO')")
    public ResponseEntity<List<PropostaResponse>> listar(
            @RequestParam(required = false) Integer empresaId) {
        return ResponseEntity.ok(propostaService.listarPorEmpresa(empresaId));
    }

    // ── Consulta por ID (Climbe + Empresa) ────────────────────────────────────

    @Operation(summary = "Buscar proposta por ID",
        description = "ADMIN/FUNCIONARIO: acessa qualquer. ROLE_EMPRESA: apenas propostas da própria empresa com status visível.",
        responses = {
            @ApiResponse(responseCode = "200", description = "Proposta encontrada",
                content = @Content(schema = @Schema(implementation = PropostaResponse.class))),
            @ApiResponse(responseCode = "404", description = "Não encontrada", content = @Content),
            @ApiResponse(responseCode = "403", description = "Acesso negado", content = @Content)
        }
    )
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO', 'EMPRESA')")
    public ResponseEntity<PropostaResponse> buscarPorId(@PathVariable Integer id) {
        return ResponseEntity.ok(propostaService.buscarPorId(id));
    }

    @Operation(summary = "Download do arquivo de proposta",
        description = "Retorna o arquivo da proposta. ROLE_EMPRESA só acessa arquivos de propostas visíveis da própria empresa.")
    @GetMapping("/{id}/arquivo")
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO', 'EMPRESA')")
    public ResponseEntity<Resource> baixarArquivo(@PathVariable Integer id) {
        Resource resource = propostaService.servirArquivo(id);
        String filename = resource.getFilename() != null ? resource.getFilename() : "proposta";
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
            .body(resource);
    }

    // ── Climbe: ciclo de vida ─────────────────────────────────────────────────

    @Operation(summary = "Editar proposta",
        description = "Atualiza titulo e/ou arquivo. Apenas em status PENDENTE ou INATIVADA. Proposta editada retorna a PENDENTE.")
    @PutMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO')")
    public ResponseEntity<PropostaResponse> editar(
            @PathVariable Integer id,
            @RequestParam(required = false) String titulo,
            @RequestPart(required = false) MultipartFile arquivo) {
        return ResponseEntity.ok(propostaService.editar(id, titulo, arquivo));
    }

    @Operation(summary = "Ativar proposta",
        description = "Transita de PENDENTE → ATIVADA. Notifica empresa cliente.")
    @PatchMapping("/{id}/ativar")
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO')")
    public ResponseEntity<PropostaResponse> ativar(@PathVariable Integer id) {
        return ResponseEntity.ok(propostaService.ativar(id));
    }

    @Operation(summary = "Inativar proposta",
        description = "Transita para INATIVADA. Não permitido para propostas APROVADAS.")
    @PatchMapping("/{id}/inativar")
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO')")
    public ResponseEntity<PropostaResponse> inativar(@PathVariable Integer id) {
        return ResponseEntity.ok(propostaService.inativar(id));
    }

    // ── Empresa cliente: análise ──────────────────────────────────────────────

    @Operation(summary = "Listar propostas da minha empresa",
        description = "Retorna propostas com status ATIVADA, EM_ANALISE, APROVADA ou RECUSADA para a empresa autenticada.")
    @GetMapping("/minha-empresa")
    @PreAuthorize("hasRole('EMPRESA')")
    public ResponseEntity<List<PropostaResponse>> listarMinhaEmpresa() {
        return ResponseEntity.ok(propostaService.listarMinhaEmpresa(getEmpresaIdLogado()));
    }

    @Operation(summary = "Iniciar análise da proposta",
        description = "Transita de ATIVADA → EM_ANALISE. Apenas ROLE_EMPRESA da empresa vinculada.")
    @PatchMapping("/{id}/iniciar-analise")
    @PreAuthorize("hasRole('EMPRESA')")
    public ResponseEntity<PropostaResponse> iniciarAnalise(@PathVariable Integer id) {
        return ResponseEntity.ok(propostaService.iniciarAnalise(id, getEmpresaIdLogado()));
    }

    @Operation(summary = "Aprovar proposta",
        description = "Transita de EM_ANALISE → APROVADA. Notifica ADMIN/FUNCIONARIO.")
    @PatchMapping("/{id}/aprovar")
    @PreAuthorize("hasRole('EMPRESA')")
    public ResponseEntity<PropostaResponse> aprovar(@PathVariable Integer id) {
        return ResponseEntity.ok(propostaService.aprovar(id, getEmpresaIdLogado()));
    }

    @Operation(summary = "Recusar proposta",
        description = "Transita de EM_ANALISE → RECUSADA. Body opcional com `justificativa`. Notifica ADMIN/FUNCIONARIO.")
    @PatchMapping("/{id}/recusar")
    @PreAuthorize("hasRole('EMPRESA')")
    public ResponseEntity<PropostaResponse> recusar(@PathVariable Integer id,
                                                      @RequestBody(required = false) RecusarPropostaDTO dto) {
        String justificativa = dto != null ? dto.justificativa() : null;
        return ResponseEntity.ok(propostaService.recusar(id, getEmpresaIdLogado(), justificativa));
    }

    private Integer getEmpresaIdLogado() {
        Object principal = SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        return ((com.climbe.api.security.EmpresaPrincipal) principal).getId();
    }
}
