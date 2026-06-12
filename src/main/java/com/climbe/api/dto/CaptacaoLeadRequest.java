package com.climbe.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record CaptacaoLeadRequest(
    @NotBlank String nomeFantasia,
    @NotBlank String razaoSocial,
    @NotBlank @Email String email,
    @NotBlank String contato
) {}
