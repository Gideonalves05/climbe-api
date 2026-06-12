package com.climbe.api.dto.cadastro;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDate;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record DocumentoResponse(
    Integer id,
    String tipoDocumento,
    String arquivoNome,
    String validado,
    String motivoRejeicao,
    @JsonFormat(pattern = "yyyy-MM-dd") LocalDate dataEnvio,
    @JsonFormat(pattern = "yyyy-MM-dd") LocalDate dataValidacao,
    Integer analistaId,
    String analistaNome
) {}
