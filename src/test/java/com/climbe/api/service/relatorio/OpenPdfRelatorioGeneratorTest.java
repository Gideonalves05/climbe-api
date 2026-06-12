package com.climbe.api.service.relatorio;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class OpenPdfRelatorioGeneratorTest {

    private final OpenPdfRelatorioGenerator gen = new OpenPdfRelatorioGenerator();

    @Test
    void gerar_retornaBytesValidos_assinaturaPDF() {
        RelatorioContexto ctx = ctxCompleto();
        byte[] bytes = gen.gerar(ctx);

        assertThat(bytes).isNotEmpty();
        // PDF magic header: %PDF-
        assertThat(bytes[0]).isEqualTo((byte) '%');
        assertThat(bytes[1]).isEqualTo((byte) 'P');
        assertThat(bytes[2]).isEqualTo((byte) 'D');
        assertThat(bytes[3]).isEqualTo((byte) 'F');
        assertThat(bytes[4]).isEqualTo((byte) '-');
    }

    @Test
    void gerar_semReunioesEPlanilhas_aindaProduzPDF() {
        RelatorioContexto ctx = new RelatorioContexto(
            100, 1, "Projeto X", "Análise breve", "Resp",
            LocalDateTime.now(),
            new RelatorioContexto.Identificacao("00.000/0001", "RS", "Fant", "Rep", "rep@c.com"),
            new RelatorioContexto.Equipe("Resp", List.of()),
            new RelatorioContexto.Marcos(LocalDate.now(), LocalDate.now().plusDays(30),
                null, LocalDateTime.now(), null),
            List.of(), List.of());

        byte[] bytes = gen.gerar(ctx);
        assertThat(bytes).isNotEmpty();
        assertThat(bytes[0]).isEqualTo((byte) '%');
    }

    @Test
    void gerar_comAnaliseMultilinhas_preservaPDFvalido() {
        RelatorioContexto ctx = new RelatorioContexto(
            100, 1, "Projeto X",
            "Linha 1\nLinha 2\n\nParágrafo 2", "Resp", LocalDateTime.now(),
            new RelatorioContexto.Identificacao("0", "RS", "F", "R", "c@c.com"),
            new RelatorioContexto.Equipe("R", List.of("M1", "M2")),
            new RelatorioContexto.Marcos(LocalDate.now(), LocalDate.now().plusDays(30),
                LocalDateTime.now(), LocalDateTime.now(), null),
            List.of(), List.of());

        byte[] bytes = gen.gerar(ctx);
        assertThat(bytes).isNotEmpty();
    }

    private RelatorioContexto ctxCompleto() {
        return new RelatorioContexto(
            100, 1, "Projeto Climbe", "Tudo entregue, metas batidas.", "Analista A",
            LocalDateTime.now(),
            new RelatorioContexto.Identificacao(
                "12.345.678/0001-99", "Empresa LTDA", "Empresa Fantasia",
                "Maria Representante", "maria@c.com • (11) 91234-5678"),
            new RelatorioContexto.Equipe("João Responsável", List.of("Ana", "Bia")),
            new RelatorioContexto.Marcos(
                LocalDate.of(2026, 1, 15), LocalDate.of(2026, 4, 15),
                LocalDateTime.of(2026, 1, 20, 10, 0),
                LocalDateTime.of(2026, 1, 25, 10, 0),
                null),
            List.of(
                new RelatorioContexto.Reuniao(LocalDate.of(2026, 2, 1), LocalTime.of(14, 0),
                    "Kickoff", "REALIZADA"),
                new RelatorioContexto.Reuniao(LocalDate.of(2026, 3, 1), LocalTime.of(14, 0),
                    "Status #2", "REALIZADA")),
            List.of(
                new RelatorioContexto.Planilha("Operacional",
                    "https://docs.google.com/spreadsheets/d/abc",
                    LocalDateTime.of(2026, 4, 1, 9, 0), "SUCESSO")));
    }
}
