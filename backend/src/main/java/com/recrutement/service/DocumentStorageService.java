package com.recrutement.service;

import com.recrutement.exception.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class DocumentStorageService {
    public record Stored(String path, String name, String type, long size, String hash) {}
    private final Path root;
    public DocumentStorageService(@Value("${app.document-dir}") String dir) throws IOException {
        root = Path.of(dir).toAbsolutePath().normalize();
        Files.createDirectories(root);
    }
    public Stored store(MultipartFile file) {
        if (file == null || file.isEmpty() || file.getSize() > 10 * 1024 * 1024)
            throw new ApiException(HttpStatus.BAD_REQUEST, "Document vide ou supérieur à 10 Mo");
        String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1).replaceAll("[\\r\\n\"]", "_");
        if (name.isBlank() || name.length() > 255 || !name.contains("."))
            throw new ApiException(HttpStatus.BAD_REQUEST, "Nom de document invalide");
        String type = name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        if (!Set.of("pdf","docx","txt","md").contains(type))
            throw new ApiException(HttpStatus.BAD_REQUEST, "Formats acceptés : PDF, DOCX, TXT, MD");
        try {
            byte[] bytes = file.getBytes();
            if (type.equals("pdf") && (bytes.length < 5 || !new String(bytes, 0, 5, java.nio.charset.StandardCharsets.US_ASCII).equals("%PDF-")))
                throw new ApiException(HttpStatus.BAD_REQUEST, "PDF invalide");
            if (type.equals("docx") && (bytes.length < 4 || bytes[0] != 'P' || bytes[1] != 'K'))
                throw new ApiException(HttpStatus.BAD_REQUEST, "DOCX invalide");
            String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
            String path = UUID.randomUUID() + "." + type;
            Files.write(resolve(path), bytes, StandardOpenOption.CREATE_NEW);
            return new Stored(path, name, type, bytes.length, hash);
        } catch (ApiException e) { throw e; }
        catch (Exception e) { throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Stockage du document impossible"); }
    }
    public Path resolve(String name) {
        Path p = root.resolve(name).normalize();
        if (!p.getParent().equals(root)) throw new ApiException(HttpStatus.BAD_REQUEST, "Chemin invalide");
        return p;
    }
    public void delete(String path) {
        try { Files.deleteIfExists(resolve(path)); } catch (IOException ignored) { }
    }
}

