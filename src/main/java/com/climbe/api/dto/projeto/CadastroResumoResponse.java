package com.climbe.api.dto.projeto;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDate;

public record CadastroResumoResponse(
    Integer id,
    String status,
    @JsonFormat(pattern = "yyyy-MM-dd") LocalDate dataValidacao
) {}
