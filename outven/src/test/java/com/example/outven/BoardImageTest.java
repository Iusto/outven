package com.example.outven;

import com.example.outven.controller.BoardImageController;
import com.example.outven.service.FileService;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;

import static org.assertj.core.api.Assertions.assertThat;

class BoardImageTest {
    @Test
    void storedAndLegacyImagesCanBeReadWithTheirActualImageType(@TempDir Path directory) throws Exception {
        FileService files = new FileService(directory.toString());
        BoardImageController images = new BoardImageController(files);
        byte[] pixel = Base64.getDecoder().decode("R0lGODlhAQABAIAAAAAAAP///ywAAAAAAQABAAACAUwAOw==");
        var upload = new MockMultipartFile("img", "테스트 그림.gif", "image/gif", pixel);
        String first = files.storeFile(upload);
        assertThat(files.storeFile(upload)).isNotEqualTo(first);
        var response = images.image(first);
        assertThat(response.getHeaders().getContentType()).isEqualTo(MediaType.IMAGE_GIF);
        assertThat(response.getBody().getContentAsByteArray()).isEqualTo(pixel);
        Files.write(directory.resolve("20250101_이전그림.gif"), pixel);
        assertThat(images.image("20250101_이전그림.gif").getBody().getContentAsByteArray()).isEqualTo(pixel);
    }
}
