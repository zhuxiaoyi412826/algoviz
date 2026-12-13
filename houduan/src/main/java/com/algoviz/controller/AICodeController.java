package com.algoviz.controller;

import com.algoviz.service.AICodeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * 编辑器内 AI 能力：自然语言转代码、代码补全、多语言互译、风格改写
 */
@Slf4j
@RestController
@RequestMapping("/api/ai/code")
@Tag(name = "AI代码助手", description = "代码生成、补全与互译改写")
public class AICodeController {

    @Autowired
    private AICodeService aiCodeService;

    @PostMapping("/generate")
    @Operation(summary = "AI 生成代码", description = "按题目或自然语言描述生成/补全指定语言代码")
    public Map<String, Object> generate(@RequestBody Map<String, Object> body) {
        return action(() -> aiCodeService.generate(body));
    }

    @PostMapping(value = "/generate/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "AI 生成代码（流式）", description = "逐段输出说明、复杂度和完整代码，完成后返回结构化结果")
    public SseEmitter generateStream(@RequestBody Map<String, Object> body, HttpServletResponse response) {
        response.setHeader("X-Accel-Buffering", "no");
        response.setHeader("Cache-Control", "no-cache");
        return aiCodeService.generateStream(body);
    }

    @PostMapping("/transform")
    @Operation(summary = "AI 代码互译/风格改写", description = "多语言互译或按指定风格重写当前代码")
    public Map<String, Object> transform(@RequestBody Map<String, Object> body) {
        return action(() -> aiCodeService.transform(body));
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
            log.error("AI 代码助手接口异常", e);
            result.put("success", false);
            result.put("message", "操作失败，请稍后重试");
        }
        return result;
    }
}
