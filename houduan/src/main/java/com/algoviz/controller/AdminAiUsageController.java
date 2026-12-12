package com.algoviz.controller;

import com.algoviz.aspect.LogOperation;
import com.algoviz.dto.ApiResponse;
import com.algoviz.entity.User;
import com.algoviz.mapper.AiCallLogMapper;
import com.algoviz.mapper.UserMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * AI 模型调用统计（后台）
 *
 * <p>统计 AI 调用次数与 Token 消耗，按用户维度展示并可对高频调用用户执行封禁/解封。</p>
 */
@RestController
@RequestMapping("/api/admin/ai-usage")
@Tag(name = "AI用量统计", description = "AI 模型调用次数、Token 消耗与用户封禁")
public class AdminAiUsageController {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Autowired
    private AiCallLogMapper aiCallLogMapper;

    @Autowired
    private UserMapper userMapper;

    @GetMapping("/summary")
    @Operation(summary = "AI 调用汇总", description = "总调用次数、Token 消耗、失败次数与今日用量")
    public ApiResponse<Map<String, Object>> summary(@RequestParam(required = false) String startAt,
                                                    @RequestParam(required = false) String endAt) {
        LocalDateTime start = parseStart(startAt);
        LocalDateTime end = parseEnd(endAt);

        Map<String, Object> total = aiCallLogMapper.summary(start, end);
        Map<String, Object> today = aiCallLogMapper.todaySummary(LocalDate.now().atStartOfDay());

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("calls", value(total, "calls"));
        data.put("promptTokens", value(total, "promptTokens"));
        data.put("completionTokens", value(total, "completionTokens"));
        data.put("totalTokens", value(total, "totalTokens"));
        data.put("failedCalls", value(total, "failedCalls"));
        data.put("todayCalls", value(today, "calls"));
        data.put("todayTokens", value(today, "totalTokens"));
        return ApiResponse.success(data);
    }

    @GetMapping("/by-user")
    @Operation(summary = "按用户统计", description = "按调用用户聚合调用次数与 Token 消耗，并返回账号状态")
    public ApiResponse<Map<String, Object>> byUser(@RequestParam(required = false) String startAt,
                                                   @RequestParam(required = false) String endAt,
                                                   @RequestParam(defaultValue = "1") int page,
                                                   @RequestParam(defaultValue = "20") int pageSize) {
        LocalDateTime start = parseStart(startAt);
        LocalDateTime end = parseEnd(endAt);
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(pageSize, 1), 200);

        List<Map<String, Object>> list = aiCallLogMapper.groupByUser(start, end, (safePage - 1) * safeSize, safeSize);
        int total = aiCallLogMapper.countUserGroups(start, end);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("list", list);
        data.put("total", total);
        return ApiResponse.success(data);
    }

    @GetMapping("/by-model")
    @Operation(summary = "按模型统计", description = "按模型聚合调用次数与 Token 消耗")
    public ApiResponse<List<Map<String, Object>>> byModel(@RequestParam(required = false) String startAt,
                                                          @RequestParam(required = false) String endAt) {
        return ApiResponse.success(aiCallLogMapper.groupByModel(parseStart(startAt), parseEnd(endAt)));
    }

    @GetMapping("/logs")
    @Operation(summary = "调用明细", description = "分页查询 AI 调用明细")
    public ApiResponse<Map<String, Object>> logs(@RequestParam(required = false) String startAt,
                                                 @RequestParam(required = false) String endAt,
                                                 @RequestParam(required = false) Long userId,
                                                 @RequestParam(defaultValue = "1") int page,
                                                 @RequestParam(defaultValue = "20") int pageSize) {
        LocalDateTime start = parseStart(startAt);
        LocalDateTime end = parseEnd(endAt);
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(pageSize, 1), 200);

        List<Map<String, Object>> list = aiCallLogMapper.pageLogs(start, end, userId, (safePage - 1) * safeSize, safeSize);
        int total = aiCallLogMapper.countLogs(start, end, userId);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("list", list);
        data.put("total", total);
        return ApiResponse.success(data);
    }

    @PutMapping("/user/{id}/status")
    @LogOperation(module = "AI用量统计", action = "修改用户状态")
    @Operation(summary = "封禁/解封用户", description = "status=0 封禁，status=1 正常")
    public ApiResponse<Void> updateUserStatus(@PathVariable Integer id, @RequestBody Map<String, Object> body) {
        Object raw = body == null ? null : body.get("status");
        Integer status;
        try {
            status = raw == null ? null : Integer.valueOf(String.valueOf(raw).trim());
        } catch (NumberFormatException e) {
            status = null;
        }
        if (status == null || (status != 0 && status != 1)) {
            return ApiResponse.error("状态值无效，只能为 0（封禁）或 1（正常）");
        }
        User user = userMapper.findById(id);
        if (user == null) {
            return ApiResponse.error("用户不存在");
        }
        userMapper.updateStatus(id, status);
        return ApiResponse.success(null);
    }

    private Object value(Map<String, Object> map, String key) {
        if (map == null) return 0;
        Object v = map.get(key);
        return v == null ? 0 : v;
    }

    private LocalDateTime parseStart(String value) {
        LocalDateTime time = parse(value);
        if (time == null) return null;
        return isDateOnly(value) ? time.toLocalDate().atStartOfDay() : time;
    }

    private LocalDateTime parseEnd(String value) {
        LocalDateTime time = parse(value);
        if (time == null) return null;
        return isDateOnly(value) ? time.toLocalDate().atTime(LocalTime.MAX) : time;
    }

    private boolean isDateOnly(String value) {
        return value != null && value.trim().length() <= 10;
    }

    private LocalDateTime parse(String value) {
        if (value == null || value.isBlank()) return null;
        String text = value.trim();
        try {
            if (text.length() <= 10) {
                return LocalDate.parse(text).atStartOfDay();
            }
            return LocalDateTime.parse(text.replace('T', ' '), DATE_TIME);
        } catch (Exception e) {
            try {
                return LocalDateTime.parse(text);
            } catch (Exception ignore) {
                return null;
            }
        }
    }
}
