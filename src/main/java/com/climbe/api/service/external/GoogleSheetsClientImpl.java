package com.climbe.api.service.external;

import com.climbe.api.service.external.util.GoogleSheetsUrlParser;
import com.google.api.client.googleapis.json.GoogleJsonResponseException;
import com.google.api.services.drive.Drive;
import com.google.api.services.drive.model.File;

import java.io.IOException;
import java.util.List;

public class GoogleSheetsClientImpl implements GoogleSheetsClient {

    private final Drive drive;
    private final String copyFolderId;

    public GoogleSheetsClientImpl(Drive drive, String copyFolderId) {
        this.drive = drive;
        this.copyFolderId = copyFolderId;
    }

    @Override
    public CopiaResultado copiar(String urlOriginal, String nomeCopia) {
        String fileId;
        try {
            fileId = GoogleSheetsUrlParser.extrairFileId(urlOriginal);
        } catch (IllegalArgumentException e) {
            return CopiaResultado.falha(truncar(e.getMessage()));
        }
        try {
            File metadata = new File().setName(nomeCopia);
            if (copyFolderId != null && !copyFolderId.isBlank()) {
                metadata.setParents(List.of(copyFolderId));
            }
            File copia = drive.files().copy(fileId, metadata).execute();
            String googleFileId = copia.getId();
            String urlCopia = "https://docs.google.com/spreadsheets/d/" + googleFileId;
            return CopiaResultado.sucesso(googleFileId, urlCopia);
        } catch (GoogleJsonResponseException e) {
            return CopiaResultado.falha(truncar(
                "Google API error " + e.getStatusCode() + ": " + e.getStatusMessage() + " - " + e.getDetails()));
        } catch (IOException e) {
            return CopiaResultado.falha(truncar("Falha de comunicação com Google Drive: " + e.getMessage()));
        } catch (Exception e) {
            return CopiaResultado.falha(truncar("Erro inesperado ao copiar planilha: " + e.getMessage()));
        }
    }

    private String truncar(String s) {
        if (s == null) return null;
        return s.length() > 2000 ? s.substring(0, 2000) : s;
    }
}
