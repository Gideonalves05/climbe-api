package com.climbe.api.dto.projeto;

import jakarta.validation.constraints.NotBlank;

public record AtualizarStatusReuniaoRequest(
    @NotBlank String status
) {}
