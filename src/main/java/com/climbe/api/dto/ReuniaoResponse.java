package com.climbe.api.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ReuniaoResponse(
    Integer id,
    String titulo,
    Integer empresaId,
    String nomeEmpresa,
    @JsonFormat(pattern = "yyyy-MM-dd") LocalDate data,
    @JsonFormat(pattern = "HH:mm") LocalTime hora,
    Boolean presencial,
    String local,
    String pauta,
    String status,
    List<ParticipanteInfo> participantes
) {
    public record ParticipanteInfo(Integer id, String nome) {}
}
