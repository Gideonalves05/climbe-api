package com.climbe.api.controller;

import com.climbe.api.dto.contrato.AdicionarMembroEquipeRequest;
import com.climbe.api.dto.contrato.ContratoResponse;
import com.climbe.api.dto.contrato.DesignarResponsavelRequest;
import com.climbe.api.dto.contrato.EquipeContratoResponse;
import com.climbe.api.dto.contrato.RecusarContratoRequest;
import com.climbe.api.security.EmpresaPrincipal;
import com.climbe.api.service.ContratoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.core.io.Resource;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/contratos")
@Tag(name = "Contratos", description = "Criação, designação de equipe e ciclo de vida do contrato")
@SecurityRequirement(name = "Bearer")
public class ContratoController {

    private final ContratoService contratoService;

    public ContratoController(ContratoService contratoService) {
        this.contratoService = contratoService;
    }

    // ── Climbe: criação e listagem ────────────────────────────────────────────

    @Operation(
        summary = "Criar contrato",
        description = "Cria um contrato em RASCUNHO a partir de uma proposta APROVADA (multipart/form-data com o documento).",
        responses = {
            @ApiResponse(responseCode = "201", description = "Contrato criado com status RASCUNHO",
                content = @Content(schema = @Schema(implementation = ContratoResponse.class))),
            @ApiResponse(responseCode = "404", description = "Proposta não encontrada", content = @Content),
            @ApiResponse(responseCode = "409", description = "Proposta não aprovada ou já possui contrato", content = @Content),
            @ApiResponse(responseCode = "400", description = "Documento não fornecido", content = @Content),
            @ApiResponse(responseCode = "403", description = "Acesso negado", content = @Content)
        }
    )
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO')")
    public ResponseEntity<ContratoResponse> criar(
            @RequestParam Integer propostaId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim,
            @RequestParam BigDecimal valor,
            @RequestPart MultipartFile documento) {
        return ResponseEntity.status(201)
            .body(contratoService.criarContrato(propostaId, dataInicio, dataFim, valor, documento));
    }

    @Operation(summary = "Listar contratos (Climbe)",
        description = "Filtra com `?propostaId=` ou `?empresaId=`. Sem filtro retorna todos, ordenados por data desc.")
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO')")
    public ResponseEntity<List<ContratoResponse>> listar(
            @RequestParam(required = false) Integer propostaId,
            @RequestParam(required = false) Integer empresaId) {
        return ResponseEntity.ok(contratoService.listarContratos(propostaId, empresaId));
    }

    // ── Consulta por ID e documento (Climbe + Empresa) ────────────────────────

    @Operation(summary = "Buscar contrato por ID",
        description = "ADMIN/FUNCIONARIO: acessa qualquer. ROLE_EMPRESA: apenas contratos da própria empresa com status visível.")
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO', 'EMPRESA')")
    public ResponseEntity<ContratoResponse> buscarPorId(@PathVariable Integer id) {
        return ResponseEntity.ok(contratoService.buscarPorId(id));
    }

    @Operation(summary = "Download do documento do contrato",
        description = "Retorna o documento. ROLE_EMPRESA só acessa documentos de contratos visíveis da própria empresa.")
    @GetMapping("/{id}/documento")
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO', 'EMPRESA')")
    public ResponseEntity<Resource> baixarDocumento(@PathVariable Integer id) {
        Resource resource = contratoService.servirDocumento(id);
        String filename = resource.getFilename() != null ? resource.getFilename() : "contrato";
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
            .body(resource);
    }

    // ── Climbe: edição e ciclo de vida ────────────────────────────────────────

    @Operation(summary = "Editar contrato",
        description = "Atualiza datas, valor e/ou documento. Apenas em status RASCUNHO ou RECUSADO. Contrato editado retorna a RASCUNHO.")
    @PutMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO')")
    public ResponseEntity<ContratoResponse> editar(
            @PathVariable Integer id,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim,
            @RequestParam(required = false) BigDecimal valor,
            @RequestPart(required = false) MultipartFile documento) {
        return ResponseEntity.ok(contratoService.editar(id, dataInicio, dataFim, valor, documento));
    }

    @Operation(summary = "Enviar contrato",
        description = "Transita de RASCUNHO → ENVIADO. Exige profissional responsável e documento. Notifica a empresa cliente.")
    @PatchMapping("/{id}/enviar")
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO')")
    public ResponseEntity<ContratoResponse> enviar(@PathVariable Integer id) {
        return ResponseEntity.ok(contratoService.enviar(id));
    }

    @Operation(summary = "Cancelar contrato",
        description = "Transita para CANCELADO. Não permitido para contratos APROVADOS.")
    @PatchMapping("/{id}/cancelar")
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO')")
    public ResponseEntity<ContratoResponse> cancelar(@PathVariable Integer id) {
        return ResponseEntity.ok(contratoService.cancelar(id));
    }

    // ── Climbe: designação de equipe ──────────────────────────────────────────

    @Operation(summary = "Designar profissional responsável",
        description = "Define o profissional responsável principal do contrato. Apenas em status RASCUNHO ou RECUSADO.")
    @PutMapping("/{id}/responsavel")
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO')")
    public ResponseEntity<ContratoResponse> designarResponsavel(
            @PathVariable Integer id,
            @RequestBody DesignarResponsavelRequest request) {
        return ResponseEntity.ok(contratoService.designarResponsavel(id, request.usuarioId()));
    }

    @Operation(summary = "Adicionar profissional à equipe",
        description = "Inclui um profissional no elenco da equipe do contrato. Apenas em status RASCUNHO ou RECUSADO.")
    @PostMapping("/{id}/equipe")
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO')")
    public ResponseEntity<ContratoResponse> adicionarMembroEquipe(
            @PathVariable Integer id,
            @RequestBody AdicionarMembroEquipeRequest request) {
        return ResponseEntity.ok(contratoService.adicionarMembroEquipe(id, request.usuarioId()));
    }

    @Operation(summary = "Remover profissional da equipe",
        description = "Remove um profissional do elenco da equipe do contrato. Apenas em status RASCUNHO ou RECUSADO.")
    @DeleteMapping("/{id}/equipe/{usuarioId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO')")
    public ResponseEntity<ContratoResponse> removerMembroEquipe(
            @PathVariable Integer id,
            @PathVariable Integer usuarioId) {
        return ResponseEntity.ok(contratoService.removerMembroEquipe(id, usuarioId));
    }

    @Operation(summary = "Consultar equipe do contrato",
        description = "Retorna o profissional responsável e a lista de profissionais da equipe.")
    @GetMapping("/{id}/equipe")
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO')")
    public ResponseEntity<EquipeContratoResponse> consultarEquipe(@PathVariable Integer id) {
        return ResponseEntity.ok(contratoService.consultarEquipe(id));
    }

    // ── Empresa cliente: análise e aceite ─────────────────────────────────────

    @Operation(summary = "Listar contratos da minha empresa",
        description = "Retorna contratos com status ENVIADO, EM_ANALISE, APROVADO ou RECUSADO para a empresa autenticada.")
    @GetMapping("/minha-empresa")
    @PreAuthorize("hasRole('EMPRESA')")
    public ResponseEntity<List<ContratoResponse>> listarMinhaEmpresa() {
        return ResponseEntity.ok(contratoService.listarMinhaEmpresa(getEmpresaIdLogado()));
    }

    @Operation(summary = "Iniciar análise do contrato",
        description = "Transita de ENVIADO → EM_ANALISE. Apenas ROLE_EMPRESA da empresa vinculada.")
    @PatchMapping("/{id}/iniciar-analise")
    @PreAuthorize("hasRole('EMPRESA')")
    public ResponseEntity<ContratoResponse> iniciarAnalise(@PathVariable Integer id) {
        return ResponseEntity.ok(contratoService.iniciarAnalise(id, getEmpresaIdLogado()));
    }

    @Operation(summary = "Aprovar contrato",
        description = "Transita de EM_ANALISE → APROVADO. Notifica ADMIN/FUNCIONARIO e o profissional responsável.")
    @PatchMapping("/{id}/aprovar")
    @PreAuthorize("hasRole('EMPRESA')")
    public ResponseEntity<ContratoResponse> aprovar(@PathVariable Integer id) {
        return ResponseEntity.ok(contratoService.aprovar(id, getEmpresaIdLogado()));
    }

    @Operation(summary = "Recusar contrato",
        description = "Transita de EM_ANALISE → RECUSADO. Body opcional com `justificativa`. Notifica ADMIN/FUNCIONARIO.")
    @PatchMapping("/{id}/recusar")
    @PreAuthorize("hasRole('EMPRESA')")
    public ResponseEntity<ContratoResponse> recusar(
            @PathVariable Integer id,
            @RequestBody(required = false) RecusarContratoRequest request) {
        String justificativa = request != null ? request.justificativa() : null;
        return ResponseEntity.ok(contratoService.recusar(id, getEmpresaIdLogado(), justificativa));
    }

    private Integer getEmpresaIdLogado() {
        Object principal = SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        return ((EmpresaPrincipal) principal).getId();
    }
}
