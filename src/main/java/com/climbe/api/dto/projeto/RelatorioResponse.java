package com.climbe.api.dto.projeto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record RelatorioResponse(
    Integer id,
    Integer contratoId,
    Integer versao,
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss") LocalDateTime geradoEm,
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss") LocalDateTime apresentadoEm,
    String urlDownload,
    String analiseConsolidada,
    String criadoPor,
    IdentificacaoSecao identificacao,
    EquipeSecao equipe,
    MarcosSecao marcos,
    List<ReuniaoResumida> reunioes,
    List<PlanilhaResumida> planilhas
) {
    public record IdentificacaoSecao(
        String cnpj,
        String razaoSocial,
        String fantasia,
        String representante,
        String contatos
    ) {}

    public record EquipeSecao(
        String responsavelNome,
        List<String> membros
    ) {}

    public record MarcosSecao(
        @JsonFormat(pattern = "yyyy-MM-dd") LocalDate dataConfirmacao,
        @JsonFormat(pattern = "yyyy-MM-dd") LocalDate prazoConclusao,
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss") LocalDateTime elencoFinalizadoEm,
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss") LocalDateTime dataLiberacaoFerramentas,
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss") LocalDateTime dataEncerramento
    ) {}

    public record ReuniaoResumida(
        @JsonFormat(pattern = "yyyy-MM-dd") LocalDate data,
        @JsonFormat(pattern = "HH:mm") LocalTime hora,
        String titulo,
        String status
    ) {}

    public record PlanilhaResumida(
        String nome,
        String urlGoogleSheets,
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss") LocalDateTime ultimoBackupEm,
        String ultimoBackupStatus
    ) {}
}
