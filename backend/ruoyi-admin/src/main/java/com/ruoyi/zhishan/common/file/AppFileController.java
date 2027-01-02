package com.ruoyi.zhishan.common.file;

import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.ApiResponse;
import com.ruoyi.zhishan.common.error.ErrorCode;
import com.ruoyi.zhishan.common.web.WebSupport;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * App 端图片上传（咨询师 / 倾听师入驻认证材料）。
 * POST /api/v1/app/files（multipart: file）→ { url, name, size }。
 * 仅允许常见图片格式，单文件不超过 5MB；文件落本地临时目录，经 /uploads/** 静态访问。
 */
@RestController
@RequestMapping("/api/v1/app/files")
public class AppFileController {
    private static final long MAX_BYTES = 5L * 1024 * 1024;
    private static final Map<String, String> ALLOWED_TYPES = Map.of(
            "image/jpeg", "jpg",
            "image/jpg", "jpg",
            "image/png", "png",
            "image/webp", "webp");

    @PostMapping
    public ApiResponse<Map<String, Object>> upload(@RequestParam("file") MultipartFile file, HttpServletRequest request) {
        if (file == null || file.isEmpty()) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "请选择要上传的图片");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "图片大小不能超过 5MB");
        }
        String contentType = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT);
        String ext = ALLOWED_TYPES.get(contentType);
        if (ext == null) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "仅支持 JPG、PNG、WEBP 格式的图片");
        }
        String filename = UUID.randomUUID().toString().replace("-", "") + "." + ext;
        try {
            Path dir = uploadDir();
            Files.createDirectories(dir);
            file.transferTo(dir.resolve(filename).toFile());
        } catch (IOException e) {
            throw new ApiException(ErrorCode.SYSTEM_INTERNAL_ERROR, "图片上传失败，请稍后重试");
        }
        String base = request.getScheme() + "://" + request.getServerName() + ":" + request.getServerPort();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("url", base + "/uploads/" + filename);
        out.put("name", filename);
        out.put("size", file.getSize());
        return ApiResponse.ok(out, WebSupport.trace(request));
    }

    /** 本地联调上传目录（与静态资源映射共用）。 */
    public static Path uploadDir() {
        return Paths.get(System.getProperty("java.io.tmpdir"), "zhishan-uploads").toAbsolutePath().normalize();
    }
}
