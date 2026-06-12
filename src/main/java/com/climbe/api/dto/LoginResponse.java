package com.climbe.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record LoginResponse(
    String token,
    String tipo,
    String nome,
    String cargo,
    String razaoSocial
) {}
