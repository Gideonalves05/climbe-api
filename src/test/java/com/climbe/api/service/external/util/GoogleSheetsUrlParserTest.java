package com.climbe.api.service.external.util;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GoogleSheetsUrlParserTest {

    @Test
    void extrairFileId_urlPadrao() {
        String fileId = GoogleSheetsUrlParser.extrairFileId(
            "https://docs.google.com/spreadsheets/d/1AbCdEfGhIjKlMnOp/edit#gid=0");
        assertThat(fileId).isEqualTo("1AbCdEfGhIjKlMnOp");
    }

    @Test
    void extrairFileId_urlSemSufixo() {
        String fileId = GoogleSheetsUrlParser.extrairFileId(
            "https://docs.google.com/spreadsheets/d/abc-123_XYZ");
        assertThat(fileId).isEqualTo("abc-123_XYZ");
    }

    @Test
    void extrairFileId_urlInvalida_lancaException() {
        assertThatThrownBy(() -> GoogleSheetsUrlParser.extrairFileId("https://example.com/foo"))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void extrairFileId_nulo_lancaException() {
        assertThatThrownBy(() -> GoogleSheetsUrlParser.extrairFileId(null))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void isValida_true() {
        assertThat(GoogleSheetsUrlParser.isValida(
            "https://docs.google.com/spreadsheets/d/abc/edit")).isTrue();
    }

    @Test
    void isValida_false() {
        assertThat(GoogleSheetsUrlParser.isValida("https://example.com/foo")).isFalse();
        assertThat(GoogleSheetsUrlParser.isValida(null)).isFalse();
    }
}
