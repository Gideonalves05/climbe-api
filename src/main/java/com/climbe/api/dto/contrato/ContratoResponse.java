package com.climbe.api.dto.contrato;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ContratoResponse(
    Integer id,
    String status,
    @JsonFormat(pattern = "yyyy-MM-dd") LocalDate dataInicio,
    @JsonFormat(pattern = "yyyy-MM-dd") LocalDate dataFim,
    BigDecimal valor,
    String arquivoNome,
    String justificativaRecusa,
    @JsonFormat(pattern = "yyyy-MM-dd") LocalDate dataCriacao,
    Integer propostaId,
    String propostaTitulo,
    Integer empresaId,
    String nomeFantasia,
    MembroContratoResponse profissionalResponsavel,
    List<MembroContratoResponse> equipe
) {}
