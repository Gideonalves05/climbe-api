package com.climbe.api.controller;

import com.climbe.api.dto.cadastro.AtualizarDadosEmpresaRequest;
import com.climbe.api.dto.cadastro.CadastroEmpresaResponse;
import com.climbe.api.dto.cadastro.CriarCadastroRequest;
import com.climbe.api.dto.cadastro.DocumentoResponse;
import com.climbe.api.dto.cadastro.RecusarCadastroRequest;
import com.climbe.api.dto.cadastro.RejeitarDocumentoRequest;
import com.climbe.api.security.EmpresaPrincipal;
import com.climbe.api.service.CadastroEmpresaService;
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
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/cadastros-empresa")
@Tag(name = "Cadastros de Empresa", description = "Solicitação de cadastro, envio de dados e documentos, validação Climbe")
@SecurityRequirement(name = "Bearer")
public class CadastroEmpresaController {

    private final CadastroEmpresaService cadastroService;

    public CadastroEmpresaController(CadastroEmpresaService cadastroService) {
        this.cadastroService = cadastroService;
    }

    // ── Climbe: abertura, listagem, consulta ──────────────────────────────────

    @Operation(
        summary = "Abrir solicitação de cadastro",
        description = "Cria solicitação em PENDENTE_PREENCHIMENTO a partir de um contrato APROVADO. Notifica a empresa cliente.",
        responses = {
            @ApiResponse(responseCode = "201", description = "Solicitação criada",
                content = @Content(schema = @Schema(implementation = CadastroEmpresaResponse.class))),
            @ApiResponse(responseCode = "404", description = "Contrato não encontrado", content = @Content),
            @ApiResponse(responseCode = "409", description = "Contrato não aprovado ou solicitação já existe", content = @Content),
            @ApiResponse(responseCode = "403", description = "Acesso negado", content = @Content)
        }
    )
    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO')")
    public ResponseEntity<CadastroEmpresaResponse> abrir(@RequestBody CriarCadastroRequest request) {
        return ResponseEntity.status(201).body(cadastroService.abrirSolicitacao(request.contratoId()));
    }

    @Operation(summary = "Listar solicitações (Climbe)",
        description = "Filtra opcionalmente por `?status=` ou `?empresaId=`.")
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO')")
    public ResponseEntity<List<CadastroEmpresaResponse>> listar(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Integer empresaId) {
        return ResponseEntity.ok(cadastroService.listar(status, empresaId));
    }

    @Operation(summary = "Buscar solicitação por ID",
        description = "ADMIN/FUNCIONARIO acessa qualquer. ROLE_EMPRESA apenas a própria.")
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO', 'EMPRESA')")
    public ResponseEntity<CadastroEmpresaResponse> buscarPorId(@PathVariable Integer id) {
        return ResponseEntity.ok(cadastroService.buscarPorId(id));
    }

    @Operation(summary = "Listar minhas solicitações de cadastro",
        description = "Retorna solicitações da empresa autenticada.")
    @GetMapping("/minha-empresa")
    @PreAuthorize("hasRole('EMPRESA')")
    public ResponseEntity<List<CadastroEmpresaResponse>> listarMinhaEmpresa() {
        return ResponseEntity.ok(cadastroService.listarMinhaEmpresa(getEmpresaIdLogado()));
    }

    // ── Reabertura ────────────────────────────────────────────────────────────

    @Operation(summary = "Reabrir solicitação recusada",
        description = "Transita RECUSADA → PENDENTE_PREENCHIMENTO. Documentos preservados.")
    @PatchMapping("/{id}/reabrir")
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO', 'EMPRESA')")
    public ResponseEntity<CadastroEmpresaResponse> reabrir(@PathVariable Integer id) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        boolean isEmpresa = auth.getAuthorities().stream()
            .anyMatch(a -> "ROLE_EMPRESA".equals(a.getAuthority()));
        Integer empresaId = isEmpresa ? ((EmpresaPrincipal) auth.getPrincipal()).getId() : null;
        return ResponseEntity.ok(cadastroService.reabrir(id, isEmpresa, empresaId));
    }

    // ── Empresa cliente: cadastro e documentos ────────────────────────────────

    @Operation(summary = "Atualizar dados da empresa",
        description = "Apenas em status PENDENTE_PREENCHIMENTO. Grava os campos enviados na entidade Empresa.")
    @PatchMapping("/{id}/dados")
    @PreAuthorize("hasRole('EMPRESA')")
    public ResponseEntity<CadastroEmpresaResponse> atualizarDados(
            @PathVariable Integer id,
            @RequestBody AtualizarDadosEmpresaRequest request) {
        return ResponseEntity.ok(cadastroService.atualizarDadosEmpresa(id, request, getEmpresaIdLogado()));
    }

    @Operation(summary = "Enviar documento",
        description = "Multipart com `tipoDocumento` e `arquivo`. Apenas em status PENDENTE_PREENCHIMENTO.")
    @PostMapping(value = "/{id}/documentos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('EMPRESA')")
    public ResponseEntity<DocumentoResponse> enviarDocumento(
            @PathVariable Integer id,
            @RequestParam String tipoDocumento,
            @RequestPart MultipartFile arquivo) {
        DocumentoResponse resp = cadastroService.enviarDocumento(id, tipoDocumento, arquivo, getEmpresaIdLogado());
        return ResponseEntity.status(201).body(resp);
    }

    @Operation(summary = "Listar documentos da solicitação",
        description = "ADMIN/FUNCIONARIO acessa qualquer. ROLE_EMPRESA apenas da própria empresa.")
    @GetMapping("/{id}/documentos")
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO', 'EMPRESA')")
    public ResponseEntity<List<DocumentoResponse>> listarDocumentos(@PathVariable Integer id) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        boolean isEmpresa = auth.getAuthorities().stream()
            .anyMatch(a -> "ROLE_EMPRESA".equals(a.getAuthority()));
        Integer empresaId = isEmpresa ? ((EmpresaPrincipal) auth.getPrincipal()).getId() : null;
        return ResponseEntity.ok(cadastroService.listarDocumentos(id, isEmpresa, empresaId));
    }

    @Operation(summary = "Remover documento",
        description = "Apenas em status PENDENTE_PREENCHIMENTO. Documentos APROVADO não podem ser removidos.")
    @DeleteMapping("/{id}/documentos/{docId}")
    @PreAuthorize("hasRole('EMPRESA')")
    public ResponseEntity<Void> removerDocumento(@PathVariable Integer id, @PathVariable Integer docId) {
        cadastroService.removerDocumento(id, docId, getEmpresaIdLogado());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Submeter solicitação para análise",
        description = "Transita PENDENTE_PREENCHIMENTO → EM_ANALISE. Exige cadastro completo e ao menos um documento.")
    @PatchMapping("/{id}/submeter")
    @PreAuthorize("hasRole('EMPRESA')")
    public ResponseEntity<CadastroEmpresaResponse> submeter(@PathVariable Integer id) {
        return ResponseEntity.ok(cadastroService.submeter(id, getEmpresaIdLogado()));
    }

    // ── Climbe: validação ─────────────────────────────────────────────────────

    @Operation(summary = "Aprovar documento",
        description = "Transita o documento de PENDENTE → APROVADO. Registra analista e dataValidacao.")
    @PatchMapping("/{id}/documentos/{docId}/aprovar")
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO')")
    public ResponseEntity<DocumentoResponse> aprovarDocumento(
            @PathVariable Integer id,
            @PathVariable Integer docId) {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        return ResponseEntity.ok(cadastroService.aprovarDocumento(id, docId, email));
    }

    @Operation(summary = "Rejeitar documento",
        description = "Transita o documento de PENDENTE → REJEITADO. Body obrigatório com `motivo`.")
    @PatchMapping("/{id}/documentos/{docId}/rejeitar")
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO')")
    public ResponseEntity<DocumentoResponse> rejeitarDocumento(
            @PathVariable Integer id,
            @PathVariable Integer docId,
            @RequestBody RejeitarDocumentoRequest request) {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        String motivo = request != null ? request.motivo() : null;
        return ResponseEntity.ok(cadastroService.rejeitarDocumento(id, docId, motivo, email));
    }

    @Operation(summary = "Aprovar cadastro",
        description = "Transita EM_ANALISE → APROVADA. Exige todos os documentos APROVADO. Ativa a empresa.")
    @PatchMapping("/{id}/aprovar")
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO')")
    public ResponseEntity<CadastroEmpresaResponse> aprovarCadastro(@PathVariable Integer id) {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        return ResponseEntity.ok(cadastroService.aprovarCadastro(id, email));
    }

    @Operation(summary = "Recusar cadastro",
        description = "Transita EM_ANALISE → RECUSADA. Body obrigatório com `justificativa`. Documentos preservados.")
    @PatchMapping("/{id}/recusar")
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO')")
    public ResponseEntity<CadastroEmpresaResponse> recusarCadastro(
            @PathVariable Integer id,
            @RequestBody RecusarCadastroRequest request) {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        String justificativa = request != null ? request.justificativa() : null;
        return ResponseEntity.ok(cadastroService.recusarCadastro(id, justificativa, email));
    }

    // ── Download ──────────────────────────────────────────────────────────────

    @Operation(summary = "Download do arquivo do documento",
        description = "Streaming autenticado. ROLE_EMPRESA acessa apenas documentos da própria empresa.")
    @GetMapping("/{id}/documentos/{docId}/arquivo")
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO', 'EMPRESA')")
    public ResponseEntity<Resource> baixarArquivoDocumento(
            @PathVariable Integer id,
            @PathVariable Integer docId) {
        Resource resource = cadastroService.servirArquivoDocumento(id, docId);
        String filename = resource.getFilename() != null ? resource.getFilename() : "documento";
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
            .body(resource);
    }

    private Integer getEmpresaIdLogado() {
        Object principal = SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        return ((EmpresaPrincipal) principal).getId();
    }
}
