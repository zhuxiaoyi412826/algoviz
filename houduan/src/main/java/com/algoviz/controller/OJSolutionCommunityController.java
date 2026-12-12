package com.algoviz.controller;

import com.algoviz.common.exception.UnauthorizedException;
import com.algoviz.config.AuthInterceptor;
import com.algoviz.entity.OJSolutionReport;
import com.algoviz.entity.User;
import com.algoviz.service.OJSolutionImageService;
import com.algoviz.service.OJSolutionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/solutions")
@RequiredArgsConstructor
@Tag(name = "OJ题解社区", description = "题解筛选、投票、图片与举报")
public class OJSolutionCommunityController {
    private final OJSolutionService solutionService;
    private final OJSolutionImageService imageService;

    @Operation(summary = "题解筛选选项")
    @GetMapping("/filters")
    public Map<String, Object> filters(@RequestParam Long problemId) {
        return success(solutionService.filters(problemId));
    }

    @Operation(summary = "题解点赞、点踩或取消投票")
    @PostMapping("/{id}/vote")
    public Map<String, Object> vote(@PathVariable Long id,
                                    @RequestBody Map<String, String> body,
                                    HttpServletRequest request) {
        User user = requireUser(request);
        return success(solutionService.vote(user.getId().longValue(), id, body.get("vote")));
    }

    @Operation(summary = "上传题解图片")
    @PostMapping(value = "/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> uploadImage(@RequestParam("file") MultipartFile file,
                                           HttpServletRequest request) {
        return success(imageService.upload(requireUser(request), file));
    }

    @Operation(summary = "公开读取题解图片")
    @GetMapping("/images/{id}")
    public ResponseEntity<byte[]> getImage(@PathVariable String id) {
        OJSolutionImageService.ImageContent image = imageService.get(id);
        if (image == null) return ResponseEntity.notFound().build();
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType(image.contentType()));
        headers.setContentLength(image.bytes().length);
        headers.setContentDisposition(ContentDisposition.inline().build());
        headers.set("X-Content-Type-Options", "nosniff");
        headers.setCacheControl("public, max-age=86400");
        return new ResponseEntity<>(image.bytes(), headers, HttpStatus.OK);
    }

    @Operation(summary = "举报题解")
    @PostMapping("/{id}/report")
    public Map<String, Object> report(@PathVariable Long id,
                                      @RequestBody Map<String, String> body,
                                      HttpServletRequest request) {
        User user = requireUser(request);
        OJSolutionReport report = solutionService.report(user.getId().longValue(), id,
                body.get("type"), body.get("description"));
        return success(report);
    }

    private static User requireUser(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        Object value = session == null ? null : session.getAttribute(AuthInterceptor.SESSION_USER);
        if (value instanceof User user) return user;
        throw new UnauthorizedException();
    }

    private static Map<String, Object> success(Object data) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("data", data);
        return result;
    }
}
