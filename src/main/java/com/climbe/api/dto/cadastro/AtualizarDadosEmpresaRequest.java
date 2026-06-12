package com.climbe.api.dto.cadastro;

public record AtualizarDadosEmpresaRequest(
    String cnpj,
    String logradouro,
    String numero,
    String bairro,
    String cidade,
    String uf,
    String cep,
    String telefone,
    String representanteNome,
    String representanteCpf
) {}
