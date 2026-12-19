package com.ecomm.backend.controller;

import static org.springframework.http.HttpStatus.*;

import com.ecomm.backend.entity.*;
import com.ecomm.backend.repository.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import javax.imageio.ImageIO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class ImageController {

  private final Path dir;

  public ImageController(@Value("${UPLOAD_DIR:uploads}") String path) {
    dir = Path.of(path);
  }

  @PostMapping("/api/admin/images")
  public Object upload(
    @RequestParam("file") org.springframework.web.multipart.MultipartFile file
  ) throws java.io.IOException {
    try (var stream = ImageIO.createImageInputStream(file.getInputStream())) {
      var it = ImageIO.getImageReaders(stream);
      if (!it.hasNext()) throw new ResponseStatusException(BAD_REQUEST);
      var reader = it.next();
      try {
        reader.setInput(stream);
        if (
          !Set.of("PNG", "JPEG").contains(
            reader.getFormatName().toUpperCase()
          ) ||
          (long) reader.getWidth(0) * reader.getHeight(0) > 8000000
        ) throw new ResponseStatusException(BAD_REQUEST);
        var image = reader.read(0);
        var name = UUID.randomUUID() + ".png";
        Files.createDirectories(dir);
        ImageIO.write(image, "png", dir.resolve(name).toFile());
        return Map.of("url", "/api/images/" + name);
      } finally {
        reader.dispose();
      }
    }
  }

  @GetMapping(value = "/api/images/{name}", produces = "image/png")
  public byte[] read(@PathVariable String name) throws java.io.IOException {
    if (
      !name.matches("[a-f0-9-]{36}[.]png") ||
      !Files.isRegularFile(dir.resolve(name))
    ) throw new ResponseStatusException(NOT_FOUND);
    return Files.readAllBytes(dir.resolve(name));
  }
}
