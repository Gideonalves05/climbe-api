package com.climbe.api.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDate;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record PropostaResponse(
    Integer id,
    String titulo,
    String arquivoNome,
    String status,
    String justificativaRecusa,
    @JsonFormat(pattern = "yyyy-MM-dd") LocalDate dataCriacao,
    Integer empresaId,
    String nomeFantasia,
    Integer usuarioId,
    String nomeUsuario
) {}
