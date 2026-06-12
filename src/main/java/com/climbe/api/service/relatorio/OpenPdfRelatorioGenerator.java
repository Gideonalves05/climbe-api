package com.climbe.api.service.relatorio;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.time.format.DateTimeFormatter;

@Component
public class OpenPdfRelatorioGenerator implements PdfRelatorioGenerator {

    private static final DateTimeFormatter DATA_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter HORA_FMT = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DATA_HORA_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private static final Font FONT_TITULO = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18);
    private static final Font FONT_SECAO = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 13);
    private static final Font FONT_CORPO = FontFactory.getFont(FontFactory.HELVETICA, 10);
    private static final Font FONT_CORPO_BOLD = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10);
    private static final Font FONT_RODAPE = FontFactory.getFont(FontFactory.HELVETICA_OBLIQUE, 9);

    @Override
    public byte[] gerar(RelatorioContexto ctx) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4, 50, 50, 50, 50);
            PdfWriter.getInstance(doc, baos);
            doc.open();

            renderCapa(doc, ctx);
            doc.newPage();
            renderIdentificacao(doc, ctx);
            renderEquipe(doc, ctx);
            renderMarcos(doc, ctx);
            renderReunioes(doc, ctx);
            renderPlanilhas(doc, ctx);
            renderAnaliseConsolidada(doc, ctx);
            renderRodape(doc, ctx);

            doc.close();
            return baos.toByteArray();
        } catch (DocumentException | java.io.IOException e) {
            throw new RuntimeException("Erro ao gerar PDF do relatório", e);
        }
    }

    private void renderCapa(Document doc, RelatorioContexto ctx) throws DocumentException {
        Paragraph capaCabecalho = new Paragraph("CLIMBE", FONT_TITULO);
        capaCabecalho.setAlignment(Element.ALIGN_CENTER);
        doc.add(capaCabecalho);
        doc.add(espaco());

        Paragraph titulo = new Paragraph("Relatório Final do Projeto", FONT_TITULO);
        titulo.setAlignment(Element.ALIGN_CENTER);
        doc.add(titulo);
        doc.add(espaco());

        String empresaNome = ctx.identificacao() != null && ctx.identificacao().fantasia() != null
            ? ctx.identificacao().fantasia()
            : (ctx.identificacao() != null ? ctx.identificacao().razaoSocial() : "");
        Paragraph empresa = new Paragraph("Cliente: " + nullSafe(empresaNome), FONT_SECAO);
        empresa.setAlignment(Element.ALIGN_CENTER);
        doc.add(empresa);

        Paragraph projeto = new Paragraph("Projeto: " + nullSafe(ctx.tituloProjeto()), FONT_CORPO);
        projeto.setAlignment(Element.ALIGN_CENTER);
        doc.add(projeto);

        Paragraph versao = new Paragraph(
            "Versão " + ctx.versao() + " • Gerado em "
                + (ctx.geradoEm() != null ? DATA_HORA_FMT.format(ctx.geradoEm()) : "—"),
            FONT_CORPO);
        versao.setAlignment(Element.ALIGN_CENTER);
        versao.setSpacingBefore(12f);
        doc.add(versao);
    }

    private void renderIdentificacao(Document doc, RelatorioContexto ctx) throws DocumentException {
        doc.add(secao("1. Identificação"));
        if (ctx.identificacao() == null) {
            doc.add(corpo("(sem dados)"));
            return;
        }
        PdfPTable t = new PdfPTable(2);
        t.setWidthPercentage(100);
        t.setWidths(new float[]{1.2f, 3f});
        linha(t, "CNPJ", ctx.identificacao().cnpj());
        linha(t, "Razão Social", ctx.identificacao().razaoSocial());
        linha(t, "Nome Fantasia", ctx.identificacao().fantasia());
        linha(t, "Representante", ctx.identificacao().representante());
        linha(t, "Contatos", ctx.identificacao().contatos());
        doc.add(t);
    }

    private void renderEquipe(Document doc, RelatorioContexto ctx) throws DocumentException {
        doc.add(secao("2. Equipe"));
        if (ctx.equipe() == null) {
            doc.add(corpo("(sem dados)"));
            return;
        }
        doc.add(corpo("Profissional responsável: " + nullSafe(ctx.equipe().responsavelNome())));
        if (ctx.equipe().membros() != null && !ctx.equipe().membros().isEmpty()) {
            doc.add(corpoBold("Membros:"));
            for (String m : ctx.equipe().membros()) {
                doc.add(corpo("• " + m));
            }
        } else {
            doc.add(corpo("Membros: (nenhum)"));
        }
    }

    private void renderMarcos(Document doc, RelatorioContexto ctx) throws DocumentException {
        doc.add(secao("3. Marcos do Projeto"));
        if (ctx.marcos() == null) {
            doc.add(corpo("(sem dados)"));
            return;
        }
        PdfPTable t = new PdfPTable(2);
        t.setWidthPercentage(100);
        t.setWidths(new float[]{1.8f, 2.4f});
        linha(t, "Data de confirmação", formatData(ctx.marcos().dataConfirmacao()));
        linha(t, "Prazo de conclusão", formatData(ctx.marcos().prazoConclusao()));
        linha(t, "Elenco finalizado em", formatDataHora(ctx.marcos().elencoFinalizadoEm()));
        linha(t, "Ferramentas liberadas em", formatDataHora(ctx.marcos().dataLiberacaoFerramentas()));
        linha(t, "Encerrado em", formatDataHora(ctx.marcos().dataEncerramento()));
        doc.add(t);
    }

    private void renderReunioes(Document doc, RelatorioContexto ctx) throws DocumentException {
        doc.add(secao("4. Reuniões Realizadas"));
        if (ctx.reunioes() == null || ctx.reunioes().isEmpty()) {
            doc.add(corpo("(nenhuma reunião realizada)"));
            return;
        }
        PdfPTable t = new PdfPTable(4);
        t.setWidthPercentage(100);
        t.setWidths(new float[]{1.2f, 1f, 3f, 1.2f});
        cabecalhoTabela(t, "Data", "Hora", "Título", "Status");
        for (RelatorioContexto.Reuniao r : ctx.reunioes()) {
            celula(t, formatData(r.data()));
            celula(t, r.hora() != null ? HORA_FMT.format(r.hora()) : "—");
            celula(t, nullSafe(r.titulo()));
            celula(t, nullSafe(r.status()));
        }
        doc.add(t);
    }

    private void renderPlanilhas(Document doc, RelatorioContexto ctx) throws DocumentException {
        doc.add(secao("5. Planilhas Operadas"));
        if (ctx.planilhas() == null || ctx.planilhas().isEmpty()) {
            doc.add(corpo("(nenhuma planilha)"));
            return;
        }
        PdfPTable t = new PdfPTable(4);
        t.setWidthPercentage(100);
        t.setWidths(new float[]{1.6f, 3f, 1.6f, 1f});
        cabecalhoTabela(t, "Nome", "URL", "Último backup", "Status");
        for (RelatorioContexto.Planilha p : ctx.planilhas()) {
            celula(t, nullSafe(p.nome()));
            celula(t, nullSafe(p.urlGoogleSheets()));
            celula(t, formatDataHora(p.ultimoBackupEm()));
            celula(t, nullSafe(p.ultimoBackupStatus()));
        }
        doc.add(t);
    }

    private void renderAnaliseConsolidada(Document doc, RelatorioContexto ctx) throws DocumentException {
        doc.add(secao("6. Análise Consolidada"));
        String texto = ctx.analiseConsolidada();
        if (texto == null || texto.isBlank()) {
            doc.add(corpo("(análise pendente)"));
            return;
        }
        for (String linha : texto.split("\\R")) {
            Paragraph p = new Paragraph(linha, FONT_CORPO);
            p.setSpacingAfter(4f);
            doc.add(p);
        }
    }

    private void renderRodape(Document doc, RelatorioContexto ctx) throws DocumentException {
        doc.add(espaco());
        String linha = "Versão " + ctx.versao()
            + (ctx.criadoPorNome() != null ? " • Gerado por " + ctx.criadoPorNome() : "")
            + (ctx.geradoEm() != null ? " • " + DATA_HORA_FMT.format(ctx.geradoEm()) : "");
        Paragraph rodape = new Paragraph(linha, FONT_RODAPE);
        rodape.setAlignment(Element.ALIGN_RIGHT);
        rodape.setSpacingBefore(20f);
        doc.add(rodape);
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private Paragraph secao(String texto) {
        Paragraph p = new Paragraph(texto, FONT_SECAO);
        p.setSpacingBefore(12f);
        p.setSpacingAfter(6f);
        return p;
    }

    private Paragraph corpo(String texto) {
        Paragraph p = new Paragraph(nullSafe(texto), FONT_CORPO);
        p.setSpacingAfter(3f);
        return p;
    }

    private Paragraph corpoBold(String texto) {
        Paragraph p = new Paragraph(nullSafe(texto), FONT_CORPO_BOLD);
        p.setSpacingAfter(3f);
        return p;
    }

    private Paragraph espaco() {
        Paragraph p = new Paragraph(" ", FONT_CORPO);
        p.setSpacingAfter(6f);
        return p;
    }

    private void linha(PdfPTable t, String chave, String valor) {
        PdfPCell c1 = new PdfPCell(new Phrase(chave, FONT_CORPO_BOLD));
        PdfPCell c2 = new PdfPCell(new Phrase(nullSafe(valor), FONT_CORPO));
        t.addCell(c1);
        t.addCell(c2);
    }

    private void cabecalhoTabela(PdfPTable t, String... headers) {
        for (String h : headers) {
            PdfPCell c = new PdfPCell(new Phrase(h, FONT_CORPO_BOLD));
            t.addCell(c);
        }
    }

    private void celula(PdfPTable t, String texto) {
        t.addCell(new PdfPCell(new Phrase(nullSafe(texto), FONT_CORPO)));
    }

    private String formatData(java.time.LocalDate d) {
        return d != null ? DATA_FMT.format(d) : "—";
    }

    private String formatDataHora(java.time.LocalDateTime d) {
        return d != null ? DATA_HORA_FMT.format(d) : "—";
    }

    private String nullSafe(String s) {
        return s == null ? "—" : s;
    }
}
