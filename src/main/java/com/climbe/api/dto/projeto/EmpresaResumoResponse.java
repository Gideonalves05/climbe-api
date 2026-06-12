package com.climbe.api.dto.projeto;

public record EmpresaResumoResponse(
    Integer id,
    String razaoSocial,
    String nomeFantasia,
    String cnpj
) {}
