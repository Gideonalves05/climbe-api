package com.climbe.api.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

@Service
public class ArquivoService {

    @Value("${app.uploads.dir}")
    private String uploadsDir;

    public String salvar(MultipartFile arquivo) throws IOException {
        String ext = getExtension(arquivo.getOriginalFilename());
        String filename = UUID.randomUUID() + (ext.isEmpty() ? "" : "." + ext);
        Path destino = Paths.get(uploadsDir).resolve(filename);
        Files.createDirectories(destino.getParent());
        arquivo.transferTo(destino.toFile());
        return filename;
    }

    public Resource carregar(String arquivoPath) {
        Path path = Paths.get(uploadsDir).resolve(arquivoPath);
        Resource resource = new FileSystemResource(path);
        if (!resource.exists()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Arquivo não encontrado");
        }
        return resource;
    }

    public void deletar(String arquivoPath) {
        if (arquivoPath == null) return;
        try {
            Files.deleteIfExists(Paths.get(uploadsDir).resolve(arquivoPath));
        } catch (IOException ignored) {
        }
    }

    private String getExtension(String filename) {
        if (filename == null || !filename.contains(".")) return "";
        return filename.substring(filename.lastIndexOf('.') + 1);
    }
}
