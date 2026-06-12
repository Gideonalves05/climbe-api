package com.climbe.api.service.external;

public class NoopGoogleSheetsClient implements GoogleSheetsClient {

    @Override
    public CopiaResultado copiar(String urlOriginal, String nomeCopia) {
        return CopiaResultado.falha("Google Sheets não configurado (climbe.google.credentials-path vazio)");
    }
}
