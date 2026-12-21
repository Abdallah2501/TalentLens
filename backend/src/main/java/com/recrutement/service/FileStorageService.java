package com.recrutement.service;

import com.recrutement.exception.ApiException;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.PathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

@Service
public class FileStorageService {

    public record StoredFile(String storedName, String originalName) {
    }

    private static final long MAX_BYTES = 5L * 1024 * 1024;

    private final Path root;

    public FileStorageService(@Value("${app.upload-dir}") String uploadDir) {
        this.root = Path.of(uploadDir).toAbsolutePath().normalize();
    }

    @PostConstruct
    void init() throws IOException {
        Files.createDirectories(root);
    }

    /** Valide (PDF réel, taille) puis enregistre sous un nom aléatoire. */
    public StoredFile storePdf(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Aucun fichier reçu");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new ApiException(HttpStatus.PAYLOAD_TOO_LARGE, "Fichier trop volumineux (5 Mo maximum)");
        }
        if (!"application/pdf".equalsIgnoreCase(file.getContentType())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Le type MIME du CV doit être application/pdf");
        }
        try {
            byte[] data = file.getBytes();
            if (data.length < 5 || !new String(data, 0, 4, StandardCharsets.ISO_8859_1).equals("%PDF")) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Le CV doit être un fichier PDF valide");
            }
            String stored = UUID.randomUUID() + ".pdf";
            Files.write(root.resolve(stored), data);
            return new StoredFile(stored, sanitizeName(file.getOriginalFilename()));
        } catch (IOException e) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Impossible d'enregistrer le fichier");
        }
    }

    public byte[] read(String storedName) throws IOException {
        return Files.readAllBytes(resolve(storedName));
    }

    public Resource asResource(String storedName) {
        Path p = resolve(storedName);
        if (!Files.exists(p)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Fichier introuvable");
        }
        return new PathResource(p);
    }

    private Path resolve(String storedName) {
        Path p = root.resolve(storedName).normalize();
        if (!p.startsWith(root)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Chemin invalide");
        }
        return p;
    }

    private static String sanitizeName(String name) {
        if (name == null || name.isBlank()) {
            return "cv.pdf";
        }
        String base = name.replace("\\", "/");
        base = base.substring(base.lastIndexOf('/') + 1).replaceAll("[\\r\\n\"]", "_");
        return base.length() > 150 ? base.substring(base.length() - 150) : base;
    }
}
