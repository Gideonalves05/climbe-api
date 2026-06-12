package com.climbe.api.controller;

import com.climbe.api.dto.CaptacaoLeadRequest;
import com.climbe.api.dto.EmpresaResponse;
import com.climbe.api.service.CaptacaoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/captacao")
@Tag(name = "Tópico 1 — Captação do Contratante", description = "Registro inicial de empresa interessada (lead)")
@SecurityRequirement(name = "Bearer")
public class CaptacaoController {

    private final CaptacaoService captacaoService;

    public CaptacaoController(CaptacaoService captacaoService) {
        this.captacaoService = captacaoService;
    }

    @Operation(
        summary = "1.1 — Registrar dados iniciais da empresa interessada",
        description = "Cria a empresa com status LEAD a partir dos dados mínimos de captação.",
        responses = {
            @ApiResponse(responseCode = "201", description = "Lead registrado com sucesso",
                content = @Content(schema = @Schema(implementation = EmpresaResponse.class))),
            @ApiResponse(responseCode = "400", description = "Dados inválidos", content = @Content),
            @ApiResponse(responseCode = "403", description = "Acesso negado", content = @Content)
        }
    )
    @PostMapping("/leads")
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO')")
    public ResponseEntity<EmpresaResponse> registrarLead(@Valid @RequestBody CaptacaoLeadRequest req) {
        return ResponseEntity.status(201).body(captacaoService.registrarLead(req));
    }

    @Operation(
        summary = "Listar leads cadastrados",
        description = "Retorna todas as empresas com status LEAD.",
        responses = {
            @ApiResponse(responseCode = "200", description = "Lista de leads",
                content = @Content(schema = @Schema(implementation = EmpresaResponse.class))),
            @ApiResponse(responseCode = "403", description = "Acesso negado", content = @Content)
        }
    )
    @GetMapping("/leads")
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO')")
    public ResponseEntity<List<EmpresaResponse>> listarLeads() {
        return ResponseEntity.ok(captacaoService.listarLeads());
    }
}
