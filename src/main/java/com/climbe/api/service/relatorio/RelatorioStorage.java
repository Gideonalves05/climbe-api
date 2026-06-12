package com.climbe.api.service.relatorio;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

@Component
public class RelatorioStorage {

    private final Path basePath;

    public RelatorioStorage(@Value("${climbe.relatorios.storage-path:./storage/relatorios}") String basePath) {
        this.basePath = Paths.get(basePath).toAbsolutePath().normalize();
    }

    public String salvar(Integer contratoId, Integer versao, byte[] bytes) throws IOException {
        Path dir = basePath.resolve(contratoId.toString());
        Files.createDirectories(dir);
        Path arquivo = dir.resolve("v" + versao + ".pdf");
        Files.write(arquivo, bytes);
        return contratoId + "/v" + versao + ".pdf";
    }

    public Resource carregar(String relativePath) throws IOException {
        if (relativePath == null || relativePath.isBlank()) {
            throw new IOException("Caminho do relatório vazio");
        }
        Path abs = basePath.resolve(relativePath).toAbsolutePath().normalize();
        if (!abs.startsWith(basePath)) {
            throw new IOException("Caminho inválido (path traversal)");
        }
        if (!Files.exists(abs)) {
            throw new IOException("Arquivo do relatório não encontrado");
        }
        try {
            return new UrlResource(abs.toUri());
        } catch (MalformedURLException e) {
            throw new IOException("URL malformada para arquivo do relatório", e);
        }
    }

    public boolean existe(String relativePath) {
        if (relativePath == null || relativePath.isBlank()) return false;
        try {
            Path abs = basePath.resolve(relativePath).toAbsolutePath().normalize();
            return abs.startsWith(basePath) && Files.exists(abs);
        } catch (Exception e) {
            return false;
        }
    }

    Path getBasePath() { return basePath; }
}
