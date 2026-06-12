package com.climbe.api.service.relatorio;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.Resource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RelatorioStorageTest {

    @TempDir Path tempDir;
    RelatorioStorage storage;

    @BeforeEach
    void setUp() {
        storage = new RelatorioStorage(tempDir.toString());
    }

    @AfterEach
    void tearDown() throws IOException {
        // TempDir is auto-cleaned, no extra work
    }

    @Test
    void salvar_criaArquivoEDiretorio() throws IOException {
        byte[] bytes = "fake-pdf".getBytes();
        String rel = storage.salvar(100, 1, bytes);

        assertThat(rel).isEqualTo("100/v1.pdf");
        Path abs = tempDir.resolve("100/v1.pdf");
        assertThat(Files.exists(abs)).isTrue();
        assertThat(Files.readAllBytes(abs)).isEqualTo(bytes);
    }

    @Test
    void salvar_segundaVersao_naoSobrescreveAnterior() throws IOException {
        storage.salvar(100, 1, "v1".getBytes());
        storage.salvar(100, 2, "v2".getBytes());

        assertThat(Files.exists(tempDir.resolve("100/v1.pdf"))).isTrue();
        assertThat(Files.exists(tempDir.resolve("100/v2.pdf"))).isTrue();
    }

    @Test
    void carregar_pathValido_retornaResource() throws IOException {
        storage.salvar(100, 1, "ok".getBytes());

        Resource res = storage.carregar("100/v1.pdf");
        assertThat(res.exists()).isTrue();
        try (var in = res.getInputStream()) {
            assertThat(in.readAllBytes()).isEqualTo("ok".getBytes());
        }
    }

    @Test
    void carregar_pathTraversal_lancaException() {
        assertThatThrownBy(() -> storage.carregar("../../etc/passwd"))
            .isInstanceOf(IOException.class)
            .hasMessageContaining("inválido");
    }

    @Test
    void carregar_arquivoAusente_lancaException() {
        assertThatThrownBy(() -> storage.carregar("999/v1.pdf"))
            .isInstanceOf(IOException.class)
            .hasMessageContaining("não encontrado");
    }

    @Test
    void existe_arquivoExistente_true() throws IOException {
        storage.salvar(100, 1, "ok".getBytes());
        assertThat(storage.existe("100/v1.pdf")).isTrue();
    }

    @Test
    void existe_arquivoAusente_false() {
        assertThat(storage.existe("100/v1.pdf")).isFalse();
    }

    @Test
    void existe_pathInvalido_false() {
        assertThat(storage.existe("../etc/passwd")).isFalse();
        assertThat(storage.existe(null)).isFalse();
        assertThat(storage.existe("")).isFalse();
    }
}
