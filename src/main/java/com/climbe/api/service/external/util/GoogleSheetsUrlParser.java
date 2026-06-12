package com.climbe.api.service.external.util;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class GoogleSheetsUrlParser {

    private static final Pattern PATTERN = Pattern.compile("/d/([a-zA-Z0-9_-]+)");

    private GoogleSheetsUrlParser() {}

    public static String extrairFileId(String url) {
        if (url == null) {
            throw new IllegalArgumentException("URL do Google Sheets é obrigatória");
        }
        Matcher m = PATTERN.matcher(url);
        if (!m.find()) {
            throw new IllegalArgumentException("URL do Google Sheets inválida: " + url);
        }
        return m.group(1);
    }

    public static boolean isValida(String url) {
        if (url == null) return false;
        return PATTERN.matcher(url).find();
    }
}
