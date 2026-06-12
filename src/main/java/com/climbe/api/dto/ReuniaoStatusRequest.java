package com.climbe.api.dto;

import jakarta.validation.constraints.NotBlank;

public record ReuniaoStatusRequest(
    @NotBlank String status
) {}
