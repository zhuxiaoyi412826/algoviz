package com.algoviz.controller;

import com.algoviz.config.AuthInterceptor;
import com.algoviz.dto.ChatRequest;
import com.algoviz.dto.GrowthPlanRequest;
import com.algoviz.entity.LearningSetting;
import com.algoviz.entity.User;
import com.algoviz.service.AIChatService;
import com.algoviz.service.AiUsageContext;
import com.algoviz.service.GrowthPlanService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpSession;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;

@Slf4j
@RestController
@RequestMapping("/api/growth")
@Tag(name = "成长中心", description = "成长计划、每日一题、打卡和学习提醒")
public class GrowthController {

    private static final ExecutorService SSE_EXECUTOR = Executors.newCachedThreadPool();

    @Autowired
    private GrowthPlanService growthPlanService;
    @Autowired
    private AIChatService aiChatService;
    @Autowired
    private ObjectMapper objectMapper;

    @GetMapping("/dashboard")
    @Operation(summary = "成长仪表盘")
    public Map<String, Object> dashboard(HttpSession session) {
        return action(() -> growthPlanService.getDashboard(userId(session)));
    }

    @GetMapping("/plans")
    public Map<String, Object> plans(@RequestParam(required = false) String status, HttpSession session) {
        return action(() -> growthPlanService.getPlans(userId(session), status));
    }

    @GetMapping("/plans/{id}")
    public Map<String, Object> plan(@PathVariable Long id, HttpSession session) {
        return action(() -> growthPlanService.getPlan(userId(session), id));
    }

    @PostMapping("/plans")
    public Map<String, Object> createPlan(@RequestBody GrowthPlanRequest request, HttpSession session) {
        return action(() -> growthPlanService.createCustomDraft(userId(session), request));
    }

    @PostMapping("/plans/ai-draft")
    @Operation(summary = "AI 生成可编辑计划草稿")
    public Map<String, Object> createAiDraft(@RequestBody GrowthPlanRequest request, HttpSession session) {
        return action(() -> {
            try {
                return growthPlanService.createAiDraft(userId(session), request);
            } catch (IllegalArgumentException | IllegalStateException e) {
                throw e;
            } catch (Exception e) {
                log.warn("AI 成长计划生成失败", e);
                throw new IllegalStateException("AI 计划生成失败，请稍后重试或改用自定义计划");
            }
        });
    }

    @PutMapping("/plans/{id}")
    public Map<String, Object> updatePlan(@PathVariable Long id, @RequestBody GrowthPlanRequest request, HttpSession session) {
        return action(() -> growthPlanService.updateDraft(userId(session), id, request));
    }

    @PostMapping("/plans/{id}/activate")
    public Map<String, Object> activate(@PathVariable Long id, HttpSession session) {
        return action(() -> growthPlanService.activate(userId(session), id));
    }

    @PostMapping("/plans/{id}/archive")
    public Map<String, Object> archive(@PathVariable Long id, HttpSession session) {
        return action(() -> {
            growthPlanService.archive(userId(session), id);
            return Map.of("archived", true);
        });
    }

    @GetMapping("/daily-problem")
    public Map<String, Object> dailyProblem(@RequestParam(required = false) LocalDate date, HttpSession session) {
        LocalDate target = date == null ? LocalDate.now() : date;
        return action(() -> growthPlanService.getDailyProblem(userId(session), target));
    }

    @GetMapping("/checkins")
    public Map<String, Object> checkins(HttpSession session) {
        return action(() -> growthPlanService.getCheckinStats(userId(session)));
    }

    @PostMapping("/checkin/makeup")
    @Operation(summary = "计划补卡", description = "补最近 7 天内漏掉的打卡，不打断连续打卡")
    public Map<String, Object> makeupCheckin(@RequestBody Map<String, Object> body, HttpSession session) {
        return action(() -> {
            Object dateValue = body.get("date");
            if (dateValue == null || String.valueOf(dateValue).isBlank()) {
                throw new IllegalArgumentException("请选择要补卡的日期");
            }
            LocalDate date = LocalDate.parse(String.valueOf(dateValue));
            return growthPlanService.makeupCheckin(userId(session), date,
                    body.get("reason") == null ? null : String.valueOf(body.get("reason")));
        });
    }

    @GetMapping("/reminders")
    public Map<String, Object> reminders(HttpSession session) {
        return action(() -> growthPlanService.getReminders(userId(session)));
    }

    @GetMapping("/settings")
    public Map<String, Object> settings(HttpSession session) {
        return action(() -> growthPlanService.getSettings(userId(session)));
    }

    @PutMapping("/settings")
    public Map<String, Object> updateSettings(@RequestBody LearningSetting setting, HttpSession session) {
        return action(() -> growthPlanService.updateSettings(userId(session), setting));
    }

    @PostMapping(value = "/ai-chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "成长目标 AI 问答", description = "SSE 输出大方向建议，随后可调用 AI 草稿接口生成计划")
    public SseEmitter aiChatStream(@RequestBody ChatRequest request) {
        SseEmitter emitter = new SseEmitter(180_000L);
        List<ChatRequest.Message> messages = new ArrayList<>();
        messages.add(new ChatRequest.Message("system",
                "你是 AlgoViz 成长规划师。通过简洁问答了解用户的算法基础、求职或学习目标、可投入时间，给出可执行的大方向；不要编造题目 ID，不要直接输出计划 JSON。"));
        if (request.getMessages() != null) {
            request.getMessages().stream().filter(m -> m != null && m.getContent() != null)
                    .skip(Math.max(0, request.getMessages().size() - 20)).forEach(m -> {
                        if (m.getContent().length() <= 8000 && ("user".equals(m.getRole()) || "assistant".equals(m.getRole()))) {
                            messages.add(m);
                        }
                    });
        }
        ChatRequest safeRequest = new ChatRequest(messages);
        final AiUsageContext.Snapshot usageSnapshot = AiUsageContext.captureFromRequest();
        SSE_EXECUTOR.execute(() -> {
            AiUsageContext.bind(usageSnapshot);
            HttpURLConnection connection = null;
            try {
                connection = aiChatService.chat(safeRequest, true);
                int code = connection.getResponseCode();
                if (code < 200 || code >= 300) {
                    String error = readStream(connection.getErrorStream());
                    emitter.send(SseEmitter.event().data(objectMapper.writeValueAsString(
                            Map.of("error", "AI 服务调用失败（" + code + "）" + (error.isEmpty() ? "" : "，请稍后重试")))));
                    emitter.complete();
                    return;
                }
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        if (!line.startsWith("data:")) continue;
                        String data = line.substring(5).trim();
                        if (data.isEmpty() || "[DONE]".equals(data)) continue;
                        try {
                            JsonNode node = objectMapper.readTree(data);
                            String delta = node.path("choices").path(0).path("delta").path("content").asText("");
                            if (!delta.isEmpty()) {
                                emitter.send(SseEmitter.event().data(objectMapper.writeValueAsString(Map.of("d", delta))));
                            }
                        } catch (Exception ignored) {
                        }
                    }
                }
                emitter.send(SseEmitter.event().data(objectMapper.writeValueAsString(Map.of("done", true))));
                emitter.complete();
            } catch (Exception e) {
                try {
                    emitter.send(SseEmitter.event().data(objectMapper.writeValueAsString(Map.of("error", "AI 问答暂时不可用，请稍后重试"))));
                    emitter.complete();
                } catch (Exception ignored) {
                    emitter.completeWithError(e);
                }
            } finally {
                if (connection != null) connection.disconnect();
                AiUsageContext.clear();
            }
        });
        return emitter;
    }

    private Long userId(HttpSession session) {
        User user = (User) session.getAttribute(AuthInterceptor.SESSION_USER);
        if (user == null || user.getId() == null) throw new IllegalArgumentException("请先登录");
        return user.getId().longValue();
    }

    private Map<String, Object> action(Supplier<Object> supplier) {
        Map<String, Object> result = new LinkedHashMap<>();
        try {
            result.put("success", true);
            result.put("data", supplier.get());
        } catch (IllegalArgumentException | IllegalStateException e) {
            result.put("success", false);
            result.put("message", e.getMessage());
        } catch (Exception e) {
            log.error("成长中心接口异常", e);
            result.put("success", false);
            result.put("message", "操作失败，请稍后重试");
        }
        return result;
    }

    private String readStream(InputStream stream) {
        if (stream == null) return "";
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            return reader.lines().reduce("", (a, b) -> a + b);
        } catch (Exception e) {
            return "";
        }
    }
}
