package com.climbe.api.service.relatorio;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

public record RelatorioContexto(
    Integer contratoId,
    Integer versao,
    String tituloProjeto,
    String analiseConsolidada,
    String criadoPorNome,
    LocalDateTime geradoEm,
    Identificacao identificacao,
    Equipe equipe,
    Marcos marcos,
    List<Reuniao> reunioes,
    List<Planilha> planilhas
) {
    public record Identificacao(
        String cnpj, String razaoSocial, String fantasia,
        String representante, String contatos
    ) {}

    public record Equipe(
        String responsavelNome,
        List<String> membros
    ) {}

    public record Marcos(
        LocalDate dataConfirmacao,
        LocalDate prazoConclusao,
        LocalDateTime elencoFinalizadoEm,
        LocalDateTime dataLiberacaoFerramentas,
        LocalDateTime dataEncerramento
    ) {}

    public record Reuniao(
        LocalDate data, LocalTime hora,
        String titulo, String status
    ) {}

    public record Planilha(
        String nome, String urlGoogleSheets,
        LocalDateTime ultimoBackupEm, String ultimoBackupStatus
    ) {}
}
