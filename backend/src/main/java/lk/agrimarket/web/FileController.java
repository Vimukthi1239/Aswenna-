package lk.agrimarket.web;

import lk.agrimarket.service.FileStorageService;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

/** Serves re-encoded images only; names are random UUIDs validated against a strict pattern (no path traversal). */
@RestController
@RequestMapping("/api/files")
public class FileController {
    private final FileStorageService files;

    public FileController(FileStorageService files) { this.files = files; }

    @GetMapping("/{name:.+}")
    public ResponseEntity<Resource> get(@PathVariable String name) {
        Resource r = files.load(name);
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_JPEG)
                .cacheControl(CacheControl.maxAge(Duration.ofDays(30)).cachePublic().immutable())
                .header("X-Content-Type-Options", "nosniff")
                .header("Content-Security-Policy", "default-src 'none'; img-src 'self'")
                .header("Cross-Origin-Resource-Policy", "cross-origin")
                .body(r);
    }
}
