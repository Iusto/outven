package com.example.outven.controller;

import com.example.outven.service.FileService;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@Controller
@RequiredArgsConstructor
public class BoardImageController {
    private final FileService files;

    @GetMapping("/storage/{name}")
    public ResponseEntity<FileSystemResource> image(@PathVariable String name) throws IOException {
        return files.readImage(name);
    }
}
