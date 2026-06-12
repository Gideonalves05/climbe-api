package com.climbe.api.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record ReuniaoRequest(
    @NotNull Integer empresaId,
    String titulo,
    @NotNull @JsonFormat(pattern = "yyyy-MM-dd") LocalDate data,
    @JsonFormat(pattern = "HH:mm") LocalTime hora,
    Boolean presencial,
    String local,
    String pauta,
    List<Integer> participantesIds
) {}
