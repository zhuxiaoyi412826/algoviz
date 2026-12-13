package com.algoviz.controller;

import com.algoviz.dto.ApiResponse;
import com.algoviz.service.DatabaseBackupService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * 后台数据备份接口。
 *
 * 备份模式：mode=schema 仅表结构；mode=full 全部数据（表结构 + 数据）。
 */
@RestController
@RequestMapping("/api/admin/backup")
@Tag(name = "数据备份", description = "数据库表结构 / 全部数据备份与下载")
public class AdminBackupController {

    @Autowired
    private DatabaseBackupService backupService;

    @GetMapping
    @Operation(summary = "查询备份列表", description = "返回服务端已生成的备份文件，包含进行中、已完成、失败三种状态")
    public ApiResponse<List<Map<String, Object>>> listBackups() {
        return ApiResponse.success(backupService.listBackups());
    }

    @PostMapping
    @Operation(summary = "创建备份", description = "mode=schema 仅备份表结构；mode=full 备份全部数据（表结构 + 数据）。任务异步执行")
    public ApiResponse<Map<String, Object>> createBackup(
            @RequestParam(defaultValue = "full") String mode) {
        try {
            return ApiResponse.success(backupService.createBackup(mode));
        } catch (IllegalStateException e) {
            return ApiResponse.error(409, e.getMessage());
        } catch (Exception e) {
            return ApiResponse.error("创建备份失败：" + e.getMessage());
        }
    }

    @GetMapping("/dir")
    @Operation(summary = "查询服务器备份目录", description = "返回已配置的备份目录、实际生效的绝对路径和默认目录")
    public ApiResponse<Map<String, Object>> getBackupDir() {
        try {
            return ApiResponse.success(backupService.getBackupDirInfo());
        } catch (Exception e) {
            return ApiResponse.error("读取备份目录失败：" + e.getMessage());
        }
    }

    @PutMapping("/dir")
    @Operation(summary = "设置服务器备份目录", description = "保存服务器上存放备份文件的目录，留空表示恢复默认目录；目录不存在时自动创建")
    public ApiResponse<Map<String, Object>> updateBackupDir(@RequestBody(required = false) Map<String, String> body) {
        try {
            String dir = body == null ? null : body.get("dir");
            return ApiResponse.success(backupService.updateBackupDir(dir));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        } catch (Exception e) {
            return ApiResponse.error("保存备份目录失败：" + e.getMessage());
        }
    }

    @GetMapping("/{id:.+}/download")
    @Operation(summary = "下载备份文件", description = "以文件流下载已完成的 .sql 备份文件")
    public void downloadBackup(@PathVariable String id, HttpServletResponse response) throws IOException {
        File file = backupService.getDownloadFile(id);
        if (file == null) {
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("{\"code\":404,\"message\":\"备份文件不存在\"}");
            return;
        }
        // 注意：必须以流的方式直接写出，不能返回 ResponseEntity<Resource>，
        // 否则 API 日志切面序列化响应体时会调用 FileSystemResource.getOutputStream() 把文件截断。
        String encodedName = URLEncoder.encode(file.getName(), StandardCharsets.UTF_8).replace("+", "%20");
        response.setContentType(MediaType.APPLICATION_OCTET_STREAM_VALUE);
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION,
                "attachment; filename=\"" + encodedName + "\"; filename*=UTF-8''" + encodedName);
        response.setContentLengthLong(file.length());
        try (InputStream in = new FileInputStream(file);
             OutputStream out = response.getOutputStream()) {
            in.transferTo(out);
            out.flush();
        }
    }

    @DeleteMapping("/{id:.+}")
    @Operation(summary = "删除备份文件", description = "删除指定备份文件")
    public ApiResponse<Void> deleteBackup(@PathVariable String id) {
        boolean success = backupService.deleteBackup(id);
        return success ? ApiResponse.success(null) : ApiResponse.error("删除失败，文件不存在或正在备份中");
    }
}
