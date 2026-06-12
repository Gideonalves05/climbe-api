package com.climbe.api.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.*;

class ArquivoServiceTest {

    @TempDir
    Path tempDir;

    ArquivoService arquivoService;

    @BeforeEach
    void setUp() {
        arquivoService = new ArquivoService();
        ReflectionTestUtils.setField(arquivoService, "uploadsDir", tempDir.toString());
    }

    @Test
    void salvar_cria_arquivo_e_retorna_path() throws IOException {
        MockMultipartFile arquivo = new MockMultipartFile(
            "arquivo", "proposta.pdf", "application/pdf", "pdf-content".getBytes());

        String path = arquivoService.salvar(arquivo);

        assertThat(path).endsWith(".pdf");
        assertThat(Files.exists(tempDir.resolve(path))).isTrue();
    }

    @Test
    void carregar_retorna_resource_existente() throws IOException {
        Path file = Files.createFile(tempDir.resolve("test.pdf"));
        Files.writeString(file, "conteudo");

        Resource resource = arquivoService.carregar("test.pdf");

        assertThat(resource.exists()).isTrue();
    }

    @Test
    void carregar_lanca_404_se_arquivo_nao_existe() {
        assertThatThrownBy(() -> arquivoService.carregar("nao-existe.pdf"))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode().value()).isEqualTo(404));
    }

    @Test
    void deletar_remove_arquivo_existente() throws IOException {
        Path file = Files.createFile(tempDir.resolve("del.pdf"));
        assertThat(Files.exists(file)).isTrue();

        arquivoService.deletar("del.pdf");

        assertThat(Files.exists(file)).isFalse();
    }

    @Test
    void deletar_nao_lanca_excecao_para_arquivo_inexistente() {
        assertThatCode(() -> arquivoService.deletar("nao-existe.pdf")).doesNotThrowAnyException();
    }

    @Test
    void deletar_nao_lanca_excecao_para_path_nulo() {
        assertThatCode(() -> arquivoService.deletar(null)).doesNotThrowAnyException();
    }
}
