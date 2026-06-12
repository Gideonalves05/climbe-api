package com.climbe.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record EmpresaResponse(
    Integer id,
    String razaoSocial,
    String nomeFantasia,
    String email,
    String contato,
    String status
) {}
