package com.climbe.api.dto.projeto;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDate;

public record ConfirmarCadastroRequest(
    @JsonFormat(pattern = "yyyy-MM-dd") LocalDate prazoConclusao
) {}
