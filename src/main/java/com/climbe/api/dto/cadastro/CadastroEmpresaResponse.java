package com.climbe.api.dto.cadastro;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDate;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record CadastroEmpresaResponse(
    Integer id,
    String status,
    @JsonFormat(pattern = "yyyy-MM-dd") LocalDate dataCriacao,
    @JsonFormat(pattern = "yyyy-MM-dd") LocalDate dataSubmissao,
    @JsonFormat(pattern = "yyyy-MM-dd") LocalDate dataValidacao,
    String justificativaRecusa,
    Integer analistaId,
    String analistaNome,
    Integer contratoId,
    Integer empresaId,
    String nomeFantasia,
    List<DocumentoResponse> documentos
) {}
