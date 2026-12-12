package com.algoviz.controller;

import com.algoviz.entity.LearningCourse;
import com.algoviz.entity.LearningCourseChapter;
import com.algoviz.entity.LearningPath;
import com.algoviz.entity.LearningVideo;
import com.algoviz.service.LearningCenterService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

@Slf4j
@RestController
@RequestMapping("/api/admin/learning")
@Tag(name = "学习中心管理", description = "学习计划、专栏课程与视频课程的后台管理")
public class AdminLearningController {

    @Autowired
    private LearningCenterService learningCenterService;

    // ==================== 学习计划 ====================

    @GetMapping("/paths")
    @Operation(summary = "学习计划列表")
    public Map<String, Object> paths(@RequestParam(required = false) String status,
                                     @RequestParam(required = false) String keyword) {
        return action(() -> learningCenterService.adminPaths(status, keyword));
    }

    @GetMapping("/paths/{id}/problems")
    @Operation(summary = "学习计划题目列表")
    public Map<String, Object> pathProblems(@PathVariable Long id) {
        return action(() -> learningCenterService.adminPathProblems(id));
    }

    @PostMapping("/paths")
    @Operation(summary = "新增学习计划")
    public Map<String, Object> createPath(@RequestBody LearningPath path) {
        return action(() -> learningCenterService.savePath(path, true));
    }

    @PutMapping("/paths/{id}")
    @Operation(summary = "编辑学习计划")
    public Map<String, Object> updatePath(@PathVariable Long id, @RequestBody LearningPath path) {
        return action(() -> {
            path.setId(id);
            return learningCenterService.savePath(path, false);
        });
    }

    @PutMapping("/paths/{id}/problems")
    @Operation(summary = "保存学习计划题目（全量覆盖）")
    public Map<String, Object> savePathProblems(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return action(() -> {
            Object problems = body.get("problems");
            if (!(problems instanceof List<?> list)) {
                throw new IllegalArgumentException("题目列表格式不正确");
            }
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> rows = (List<Map<String, Object>>) list;
            return learningCenterService.savePathProblems(id, rows);
        });
    }

    @DeleteMapping("/paths/{id}")
    @Operation(summary = "删除学习计划")
    public Map<String, Object> deletePath(@PathVariable Long id) {
        return action(() -> {
            learningCenterService.deletePath(id);
            return Map.of("deleted", true);
        });
    }

    // ==================== 专栏课程 ====================

    @GetMapping("/courses")
    @Operation(summary = "专栏课程列表")
    public Map<String, Object> courses(@RequestParam(required = false) String status,
                                       @RequestParam(required = false) String keyword) {
        return action(() -> learningCenterService.adminCourses(status, keyword));
    }

    @PostMapping("/courses")
    @Operation(summary = "新增专栏课程")
    public Map<String, Object> createCourse(@RequestBody LearningCourse course) {
        return action(() -> learningCenterService.saveCourse(course, true));
    }

    @PutMapping("/courses/{id}")
    @Operation(summary = "编辑专栏课程")
    public Map<String, Object> updateCourse(@PathVariable Long id, @RequestBody LearningCourse course) {
        return action(() -> {
            course.setId(id);
            return learningCenterService.saveCourse(course, false);
        });
    }

    @DeleteMapping("/courses/{id}")
    @Operation(summary = "删除专栏课程")
    public Map<String, Object> deleteCourse(@PathVariable Long id) {
        return action(() -> {
            learningCenterService.deleteCourse(id);
            return Map.of("deleted", true);
        });
    }

    @GetMapping("/courses/{id}/chapters")
    @Operation(summary = "专栏章节列表")
    public Map<String, Object> chapters(@PathVariable Long id) {
        return action(() -> learningCenterService.adminChapters(id));
    }

    @GetMapping("/courses/{id}/chapters/{chapterId}")
    @Operation(summary = "专栏章节详情（含正文）")
    public Map<String, Object> chapterDetail(@PathVariable Long id, @PathVariable Long chapterId) {
        return action(() -> learningCenterService.adminChapter(chapterId));
    }

    @PostMapping("/courses/{id}/chapters")
    @Operation(summary = "新增专栏章节")
    public Map<String, Object> createChapter(@PathVariable Long id, @RequestBody LearningCourseChapter chapter) {
        return action(() -> learningCenterService.saveChapter(id, chapter, true));
    }

    @PutMapping("/courses/{id}/chapters/{chapterId}")
    @Operation(summary = "编辑专栏章节")
    public Map<String, Object> updateChapter(@PathVariable Long id, @PathVariable Long chapterId,
                                             @RequestBody LearningCourseChapter chapter) {
        return action(() -> {
            chapter.setId(chapterId);
            return learningCenterService.saveChapter(id, chapter, false);
        });
    }

    @DeleteMapping("/courses/{id}/chapters/{chapterId}")
    @Operation(summary = "删除专栏章节")
    public Map<String, Object> deleteChapter(@PathVariable Long id, @PathVariable Long chapterId) {
        return action(() -> {
            learningCenterService.deleteChapter(id, chapterId);
            return Map.of("deleted", true);
        });
    }

    // ==================== 视频课程 ====================

    @GetMapping("/videos")
    @Operation(summary = "视频课程列表")
    public Map<String, Object> videos(@RequestParam(required = false) String status,
                                      @RequestParam(required = false) String keyword) {
        return action(() -> learningCenterService.adminVideos(status, keyword));
    }

    @PostMapping("/videos")
    @Operation(summary = "新增视频课程")
    public Map<String, Object> createVideo(@RequestBody LearningVideo video) {
        return action(() -> learningCenterService.saveVideo(video, true));
    }

    @PutMapping("/videos/{id}")
    @Operation(summary = "编辑视频课程")
    public Map<String, Object> updateVideo(@PathVariable Long id, @RequestBody LearningVideo video) {
        return action(() -> {
            video.setId(id);
            return learningCenterService.saveVideo(video, false);
        });
    }

    @DeleteMapping("/videos/{id}")
    @Operation(summary = "删除视频课程")
    public Map<String, Object> deleteVideo(@PathVariable Long id) {
        return action(() -> {
            learningCenterService.deleteVideo(id);
            return Map.of("deleted", true);
        });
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
            log.error("学习中心管理接口异常", e);
            result.put("success", false);
            result.put("message", "操作失败，请稍后重试");
        }
        return result;
    }
}
