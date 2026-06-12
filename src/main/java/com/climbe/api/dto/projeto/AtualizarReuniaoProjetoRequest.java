package com.climbe.api.dto.projeto;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record AtualizarReuniaoProjetoRequest(
    String titulo,
    @JsonFormat(pattern = "yyyy-MM-dd") LocalDate data,
    @JsonFormat(pattern = "HH:mm") LocalTime hora,
    Boolean presencial,
    String local,
    String pauta,
    List<Integer> participantesIds
) {}
