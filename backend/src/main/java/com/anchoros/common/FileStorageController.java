package com.anchoros.common;

import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * 通用本地附件存储接口（供看病化验单、旅行照片、书影音封面等跨模块复用）。
 */
@RestController
@RequestMapping("/api/files")
public class FileStorageController {

    private static final Set<String> ALLOWED_EXT = Set.of("png", "jpg", "jpeg", "webp", "gif", "pdf");
    private final Path uploadRoot = Paths.get("data", "uploads").toAbsolutePath().normalize();

    public record UploadResult(String url, String originalName, long size) {}

    @PostMapping("/upload")
    public ApiResponse<UploadResult> upload(@RequestParam("file") MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("上传文件不能为空");
        }
        String original = file.getOriginalFilename() != null ? file.getOriginalFilename() : "file";
        String ext = extractExt(original);
        if (!ALLOWED_EXT.contains(ext)) {
            throw new IllegalArgumentException("仅支持 png/jpg/jpeg/webp/gif/pdf 格式文件");
        }

        LocalDate now = LocalDate.now();
        String year = String.valueOf(now.getYear());
        String month = String.format("%02d", now.getMonthValue());
        String storedName = UUID.randomUUID().toString().replace("-", "") + "." + ext;

        Path targetDir = uploadRoot.resolve(year).resolve(month).normalize();
        if (!targetDir.startsWith(uploadRoot)) {
            throw new IllegalArgumentException("非法存储路径");
        }
        Files.createDirectories(targetDir);
        Path targetFile = targetDir.resolve(storedName).normalize();
        file.transferTo(targetFile);

        String url = "/api/files/" + year + "/" + month + "/" + storedName;
        return ApiResponse.ok(new UploadResult(url, original, file.getSize()));
    }

    @GetMapping("/{year}/{month}/{filename}")
    public ResponseEntity<Resource> serve(
            @PathVariable String year,
            @PathVariable String month,
            @PathVariable String filename
    ) throws IOException {
        if (!year.matches("\\d{4}") || !month.matches("\\d{2}") || !filename.matches("[a-zA-Z0-9._-]+")) {
            throw new IllegalArgumentException("非法文件名");
        }
        Path filePath = uploadRoot.resolve(year).resolve(month).resolve(filename).normalize();
        if (!filePath.startsWith(uploadRoot) || !Files.exists(filePath)) {
            throw new ResourceNotFoundException("附件不存在: " + filename);
        }
        Resource resource = new UrlResource(filePath.toUri());
        String contentType = Files.probeContentType(filePath);
        if (contentType == null) {
            contentType = MediaType.APPLICATION_OCTET_STREAM_VALUE;
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CACHE_CONTROL, "max-age=86400")
                .contentType(MediaType.parseMediaType(contentType))
                .body(resource);
    }

    private String extractExt(String filename) {
        int idx = filename.lastIndexOf('.');
        if (idx < 0 || idx == filename.length() - 1) {
            return "";
        }
        return filename.substring(idx + 1).toLowerCase(Locale.ROOT);
    }
}
