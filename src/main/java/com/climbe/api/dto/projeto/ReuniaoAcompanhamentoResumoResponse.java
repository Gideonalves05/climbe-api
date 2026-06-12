package com.climbe.api.dto.projeto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDate;
import java.time.LocalTime;

@JsonInclude(JsonInclude.Include.ALWAYS)
public record ReuniaoAcompanhamentoResumoResponse(
    Integer id,
    String titulo,
    @JsonFormat(pattern = "yyyy-MM-dd") LocalDate data,
    @JsonFormat(pattern = "HH:mm") LocalTime hora,
    String status
) {}
