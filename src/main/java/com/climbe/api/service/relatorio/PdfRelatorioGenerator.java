package com.climbe.api.service.relatorio;

public interface PdfRelatorioGenerator {
    byte[] gerar(RelatorioContexto ctx);
}
