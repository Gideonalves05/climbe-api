package com.climbe.api.dto.projeto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDateTime;

@JsonInclude(JsonInclude.Include.ALWAYS)
public record PlanilhaBackupResponse(
    Integer id,
    String urlCopia,
    String nomeCopia,
    String googleFileId,
    String status,
    String mensagemErro,
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss") LocalDateTime dataBackup
) {}
