package com.example.outven.service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class FileService {
    private final Path directory;

    public FileService(@Value("${outven.storage-directory:static/storage}") String directory) {
        this.directory = Path.of(directory).toAbsolutePath().normalize();
    }

    public String storeFile(MultipartFile file) {
        try {
            String extension;
            try (InputStream input = file.getInputStream()) {
                extension = imageType(input);
            }
            if (extension == null) {
                throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "지원하지 않는 이미지입니다.");
            }
            Files.createDirectories(directory);
            String name = UUID.randomUUID() + "." + extension;
            Path target = directory.resolve(name);
            try (InputStream input = file.getInputStream()) {
                Files.copy(input, target);
            } catch (IOException failure) {
                Files.deleteIfExists(target);
                throw failure;
            }
            return name;
        } catch (IOException failure) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "이미지를 저장할 수 없습니다.", failure);
        }
    }

    public ResponseEntity<FileSystemResource> readImage(String name) throws IOException {
        Path root = directory;
        if (!Files.isDirectory(root) || name.contains("/") || name.contains("\\") || name.contains(":")) {
            return ResponseEntity.notFound().build();
        }
        Path file = root.resolve(name).normalize();
        if (!file.startsWith(root) || !Files.isRegularFile(file) || !file.toRealPath().startsWith(root.toRealPath())) {
            return ResponseEntity.notFound().build();
        }
        try (InputStream input = Files.newInputStream(file)) {
            String type = imageType(input);
            if (type == null) return ResponseEntity.notFound().build();
            return ResponseEntity.ok().contentType(MediaType.parseMediaType("image/" + type))
                    .body(new FileSystemResource(file));
        }
    }

    private static String imageType(InputStream input) throws IOException {
        byte[] header = input.readNBytes(12);
        String hex = HexFormat.of().formatHex(header);
        if (hex.startsWith("89504e470d0a1a0a")) return "png";
        if (hex.startsWith("ffd8ff")) return "jpeg";
        if (hex.startsWith("474946383761") || hex.startsWith("474946383961")) return "gif";
        if (hex.startsWith("52494646") && hex.endsWith("57454250") && header.length == 12) return "webp";
        if (hex.startsWith("424d")) return "bmp";
        return null;
    }
}
