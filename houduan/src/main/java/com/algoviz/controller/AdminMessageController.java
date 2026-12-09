package com.algoviz.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.algoviz.dto.ApiResponse;
import com.algoviz.service.UserMessageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/messages")
@RequiredArgsConstructor
@Tag(name = "后台站内消息", description = "站内公告群发")
public class AdminMessageController {

    private final UserMessageService userMessageService;

    @PostMapping("/broadcast")
    @Operation(summary = "群发站内公告", description = "向所有正常状态用户写入一条站内消息")
    public ApiResponse<Map<String, Object>> broadcast(@RequestBody Map<String, String> body) {
        StpUtil.checkLogin();
        String title = body == null ? null : body.get("title");
        String content = body == null ? null : body.get("content");
        String link = body == null ? null : body.get("link");
        int count = userMessageService.broadcast(title, content, link, "ANNOUNCEMENT");
        return ApiResponse.success("公告已发送", Map.of("count", count));
    }
}
