package com.climbe.api.controller;

import com.climbe.api.dto.LoginRequest;
import com.climbe.api.dto.LoginResponse;
import com.climbe.api.security.EmpresaPrincipal;
import com.climbe.api.security.JwtTokenService;
import com.climbe.api.security.UsuarioPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/auth")
@Tag(name = "Autenticação", description = "Login de funcionários Climbe e empresas clientes")
public class AuthController {

    private final JwtTokenService jwtTokenService;
    private final AuthenticationManager usuarioAuthManager;
    private final AuthenticationManager empresaAuthManager;

    public AuthController(
            JwtTokenService jwtTokenService,
            @Qualifier("usuarioAuthManager") AuthenticationManager usuarioAuthManager,
            @Qualifier("empresaAuthManager") AuthenticationManager empresaAuthManager) {
        this.jwtTokenService = jwtTokenService;
        this.usuarioAuthManager = usuarioAuthManager;
        this.empresaAuthManager = empresaAuthManager;
    }

    @Operation(
        summary = "Login de funcionário ou admin Climbe",
        description = "Autentica por email e senha. Retorna JWT com cargo e permissões.",
        responses = {
            @ApiResponse(responseCode = "200", description = "Login realizado com sucesso",
                content = @Content(schema = @Schema(implementation = LoginResponse.class))),
            @ApiResponse(responseCode = "401", description = "Credenciais inválidas", content = @Content),
            @ApiResponse(responseCode = "400", description = "Campos obrigatórios ausentes", content = @Content)
        }
    )
    @PostMapping("/login")
    public ResponseEntity<?> loginUsuario(@Valid @RequestBody LoginRequest req) {
        try {
            Authentication auth = usuarioAuthManager.authenticate(
                new UsernamePasswordAuthenticationToken(req.email(), req.senha())
            );
            UsuarioPrincipal principal = (UsuarioPrincipal) auth.getPrincipal();
            String token = jwtTokenService.gerarToken(auth, "USUARIO");
            return ResponseEntity.ok(new LoginResponse(token, "USUARIO", principal.getNomeCompleto(), principal.getCargo(), null));
        } catch (AuthenticationException e) {
            return ResponseEntity.status(401).body(Map.of("erro", "Credenciais inválidas"));
        }
    }

    @Operation(
        summary = "Login de empresa cliente Climbe",
        description = "Autentica a empresa contratante por email e senha. Retorna JWT com identificação da empresa.",
        responses = {
            @ApiResponse(responseCode = "200", description = "Login realizado com sucesso",
                content = @Content(schema = @Schema(implementation = LoginResponse.class))),
            @ApiResponse(responseCode = "401", description = "Credenciais inválidas", content = @Content),
            @ApiResponse(responseCode = "400", description = "Campos obrigatórios ausentes", content = @Content)
        }
    )
    @PostMapping("/empresa/login")
    public ResponseEntity<?> loginEmpresa(@Valid @RequestBody LoginRequest req) {
        try {
            Authentication auth = empresaAuthManager.authenticate(
                new UsernamePasswordAuthenticationToken(req.email(), req.senha())
            );
            EmpresaPrincipal principal = (EmpresaPrincipal) auth.getPrincipal();
            String token = jwtTokenService.gerarToken(auth, "EMPRESA");
            return ResponseEntity.ok(new LoginResponse(token, "EMPRESA", null, null, principal.getRazaoSocial()));
        } catch (AuthenticationException e) {
            return ResponseEntity.status(401).body(Map.of("erro", "Credenciais inválidas"));
        }
    }
}
