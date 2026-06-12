package com.climbe.api.dto.contrato;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record EquipeContratoResponse(
    MembroContratoResponse profissionalResponsavel,
    List<MembroContratoResponse> equipe
) {}
