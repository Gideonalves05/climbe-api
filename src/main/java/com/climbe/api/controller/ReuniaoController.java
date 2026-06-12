package com.climbe.api.controller;

import com.climbe.api.dto.ReuniaoRequest;
import com.climbe.api.dto.ReuniaoResponse;
import com.climbe.api.dto.ReuniaoStatusRequest;
import com.climbe.api.service.ReuniaoService;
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
@RequestMapping("/reunioes")
@Tag(name = "Tópico 1 — Captação do Contratante", description = "Agendamento e gestão de reuniões com a empresa contratante")
@SecurityRequirement(name = "Bearer")
@PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO')")
public class ReuniaoController {

    private final ReuniaoService reuniaoService;

    public ReuniaoController(ReuniaoService reuniaoService) {
        this.reuniaoService = reuniaoService;
    }

    @Operation(
        summary = "1.2 — Agendar reunião com o contratante",
        description = "Cria uma reunião vinculada a uma empresa, com participantes e pauta.",
        responses = {
            @ApiResponse(responseCode = "201", description = "Reunião criada com status AGENDADA",
                content = @Content(schema = @Schema(implementation = ReuniaoResponse.class))),
            @ApiResponse(responseCode = "404", description = "Empresa não encontrada", content = @Content),
            @ApiResponse(responseCode = "400", description = "Dados inválidos", content = @Content)
        }
    )
    @PostMapping
    public ResponseEntity<ReuniaoResponse> criar(@Valid @RequestBody ReuniaoRequest req) {
        return ResponseEntity.status(201).body(reuniaoService.criarReuniao(req));
    }

    @Operation(summary = "Buscar reunião por ID",
        responses = {
            @ApiResponse(responseCode = "200", description = "Reunião encontrada",
                content = @Content(schema = @Schema(implementation = ReuniaoResponse.class))),
            @ApiResponse(responseCode = "404", description = "Não encontrada", content = @Content)
        }
    )
    @GetMapping("/{id}")
    public ResponseEntity<ReuniaoResponse> buscarPorId(@PathVariable Integer id) {
        return ResponseEntity.ok(reuniaoService.buscarPorId(id));
    }

    @Operation(summary = "Listar reuniões",
        description = "Filtra por empresa com `?empresaId=`. Sem filtro retorna todas, ordenadas por data desc.")
    @GetMapping
    public ResponseEntity<List<ReuniaoResponse>> listar(
            @RequestParam(required = false) Integer empresaId) {
        return ResponseEntity.ok(reuniaoService.listarPorEmpresa(empresaId));
    }

    @Operation(
        summary = "Atualizar status da reunião",
        description = "Valores válidos: AGENDADA, REALIZADA, CANCELADA.",
        responses = {
            @ApiResponse(responseCode = "200", description = "Status atualizado",
                content = @Content(schema = @Schema(implementation = ReuniaoResponse.class))),
            @ApiResponse(responseCode = "400", description = "Status inválido", content = @Content),
            @ApiResponse(responseCode = "404", description = "Reunião não encontrada", content = @Content)
        }
    )
    @PatchMapping("/{id}/status")
    public ResponseEntity<ReuniaoResponse> atualizarStatus(
            @PathVariable Integer id,
            @Valid @RequestBody ReuniaoStatusRequest req) {
        return ResponseEntity.ok(reuniaoService.atualizarStatus(id, req.status()));
    }
}
