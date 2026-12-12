package com.algoviz.service;

import com.algoviz.common.enums.ErrorCode;
import com.algoviz.common.exception.BusinessException;
import com.algoviz.entity.FileStorage;
import com.algoviz.entity.User;
import com.algoviz.mapper.FileStorageMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class OJSolutionImageService {
    private static final long MAX_SIZE = 10 * 1024 * 1024L;
    private static final Path UPLOAD_DIR = Paths.get("./uploads");
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("png", "jpg", "jpeg", "gif", "webp");
    private static final Set<String> ALLOWED_MIME_TYPES = Set.of(
            "image/png", "image/jpeg", "image/gif", "image/webp");

    private final FileStorageMapper fileStorageMapper;

    public Map<String, Object> upload(User user, MultipartFile file) {
        if (user == null) throw new BusinessException(ErrorCode.UNAUTHORIZED);
        if (file == null || file.isEmpty() || file.getSize() <= 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "图片不能为空");
        }
        if (file.getSize() > MAX_SIZE) {
            throw new BusinessException(ErrorCode.FILE_TOO_LARGE, "题解图片不能超过 10MB");
        }

        String originalName = file.getOriginalFilename();
        String extension = extension(originalName);
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new BusinessException(ErrorCode.FILE_TYPE_NOT_ALLOWED,
                    "仅允许 PNG、JPG、JPEG、GIF、WEBP 图片");
        }
        String declaredMime = file.getContentType() == null ? ""
                : file.getContentType().trim().toLowerCase(Locale.ROOT);
        if (!declaredMime.equals(mimeForExtension(extension))) {
            throw new BusinessException(ErrorCode.FILE_TYPE_NOT_ALLOWED, "图片 MIME 与扩展名不匹配");
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "图片读取失败");
        }
        if (bytes.length == 0 || bytes.length > MAX_SIZE) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "图片内容为空或超过 10MB");
        }
        String actualFormat = detectFormat(bytes);
        if (actualFormat == null || !actualFormat.equals(formatForExtension(extension))
                || !isDecodable(actualFormat, bytes)) {
            throw new BusinessException(ErrorCode.FILE_TYPE_NOT_ALLOWED, "图片真实内容与扩展名不匹配或文件已损坏");
        }

        String id = UUID.randomUUID().toString().replace("-", "");
        String storedExtension = "jpeg".equals(extension) ? "jpg" : extension;
        String fileName = id + "." + storedExtension;
        Path target = UPLOAD_DIR.resolve(fileName).normalize();
        String url = "/api/solutions/images/" + id;
        try {
            Files.createDirectories(UPLOAD_DIR);
            Files.write(target, bytes, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
            FileStorage storage = new FileStorage();
            storage.setId(id);
            storage.setFileName(fileName);
            storage.setOriginalName(truncate(originalName == null ? fileName : originalName, 255));
            storage.setFileType(declaredMime);
            storage.setFileSize((long) bytes.length);
            storage.setFilePath(target.toString());
            storage.setStorageType("local");
            storage.setDownloadUrl(url);
            storage.setUploaderId(String.valueOf(user.getId()));
            storage.setUploaderName(truncate(user.getUsername(), 100));
            storage.setCreateTime(LocalDateTime.now().toString());
            try {
                fileStorageMapper.insert(storage);
            } catch (RuntimeException e) {
                Files.deleteIfExists(target);
                throw e;
            }
        } catch (IOException e) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "图片保存失败");
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", id);
        data.put("url", url);
        return data;
    }

    public ImageContent get(String id) {
        FileStorage storage = fileStorageMapper.findById(id);
        if (storage == null || storage.getFileType() == null
                || !ALLOWED_MIME_TYPES.contains(storage.getFileType())
                || !("/api/solutions/images/" + id).equals(storage.getDownloadUrl())) {
            return null;
        }
        try {
            Path path = Paths.get(storage.getFilePath());
            if (!Files.isRegularFile(path) || Files.size(path) > MAX_SIZE) return null;
            byte[] bytes = Files.readAllBytes(path);
            String format = detectFormat(bytes);
            if (format == null || !storage.getFileType().equals(mimeForFormat(format))
                    || !isDecodable(format, bytes)) {
                return null;
            }
            return new ImageContent(bytes, storage.getFileType());
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    private static boolean isDecodable(String format, byte[] bytes) {
        if ("webp".equals(format)) {
            if (bytes.length < 20) return false;
            String chunk = new String(bytes, 12, 4, java.nio.charset.StandardCharsets.US_ASCII);
            if (!Set.of("VP8 ", "VP8L", "VP8X").contains(chunk)) return false;
            long riffSize = (bytes[4] & 0xffL) | ((bytes[5] & 0xffL) << 8)
                    | ((bytes[6] & 0xffL) << 16) | ((bytes[7] & 0xffL) << 24);
            return riffSize + 8 == bytes.length;
        }
        try {
            return ImageIO.read(new ByteArrayInputStream(bytes)) != null;
        } catch (IOException e) {
            return false;
        }
    }

    private static String detectFormat(byte[] b) {
        if (b.length >= 8 && (b[0] & 0xff) == 0x89 && b[1] == 'P' && b[2] == 'N'
                && b[3] == 'G' && (b[4] & 0xff) == 0x0D && (b[5] & 0xff) == 0x0A
                && (b[6] & 0xff) == 0x1A && (b[7] & 0xff) == 0x0A) return "png";
        if (b.length >= 3 && (b[0] & 0xff) == 0xFF && (b[1] & 0xff) == 0xD8
                && (b[2] & 0xff) == 0xFF) return "jpg";
        if (b.length >= 6 && b[0] == 'G' && b[1] == 'I' && b[2] == 'F' && b[3] == '8'
                && (b[4] == '7' || b[4] == '9') && b[5] == 'a') return "gif";
        if (b.length >= 16 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') return "webp";
        return null;
    }

    private static String extension(String filename) {
        if (filename == null) return "";
        int slash = Math.max(filename.lastIndexOf('/'), filename.lastIndexOf('\\'));
        int dot = filename.lastIndexOf('.');
        if (dot <= slash || dot == filename.length() - 1) return "";
        return filename.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private static String formatForExtension(String extension) {
        return "jpeg".equals(extension) ? "jpg" : extension;
    }

    private static String mimeForExtension(String extension) {
        return switch (extension) {
            case "png" -> "image/png";
            case "jpg", "jpeg" -> "image/jpeg";
            case "gif" -> "image/gif";
            case "webp" -> "image/webp";
            default -> "";
        };
    }

    private static String mimeForFormat(String format) {
        return "jpg".equals(format) ? "image/jpeg" : mimeForExtension(format);
    }

    private static String truncate(String value, int max) {
        if (value == null) return null;
        return value.length() > max ? value.substring(0, max) : value;
    }

    public record ImageContent(byte[] bytes, String contentType) {}
}
