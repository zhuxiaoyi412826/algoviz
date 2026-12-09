package com.algoviz.controller;

import com.algoviz.annotation.ResponseWatermark;
import com.algoviz.entity.ProblemList;
import com.algoviz.entity.User;
import com.algoviz.entity.UserOauth;
import com.algoviz.mapper.GrowthPlanMapper;
import com.algoviz.mapper.LoginLogMapper;
import com.algoviz.mapper.ProblemListMapper;
import com.algoviz.mapper.SubmissionMapper;
import com.algoviz.service.GrowthPlanService;
import com.algoviz.service.OauthLoginService;
import com.algoviz.service.UserService;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@RestController
@RequestMapping("/api/users")
@Tag(name = "用户管理", description = "用户管理相关接口")
public class UserManagementController {

    private static final Logger logger = LoggerFactory.getLogger(UserManagementController.class);

    @Autowired
    private UserService userService;

    @Autowired
    private OauthLoginService oauthLoginService;

    @Autowired
    private GrowthPlanService growthPlanService;

    @Autowired
    private SubmissionMapper submissionMapper;

    @Autowired
    private LoginLogMapper loginLogMapper;

    @Autowired
    private GrowthPlanMapper growthPlanMapper;

    @Autowired
    private ProblemListMapper problemListMapper;

    @Autowired
    private ObjectMapper objectMapper;

    @GetMapping
    @ResponseWatermark // 敏感接口示例：真实用户列表（根节点为原始 Map，_watermark 直接追加在同层）
    @Operation(summary = "获取用户列表", description = "分页获取用户列表，支持关键词搜索、性别/账号状态/登录状态筛选、注册时间排序")
    public Map<String, Object> getUsers(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer gender,      // 1=男 0=女
            @RequestParam(required = false) Integer status,      // 1=正常 0=封禁 -1=注销
            @RequestParam(required = false) Integer loginStatus,   // 0=在线 1=离线
            @RequestParam(required = false, defaultValue = "desc") String order,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "100") int pageSize) {
        logger.info("获取用户列表 - 关键词: {}, 性别: {}, 账号状态: {}, 登录状态: {}, 排序: {}, page: {}, pageSize: {}", keyword, gender, status, loginStatus, order, page, pageSize);

        Map<String, Object> result = new HashMap<>();
        List<User> users = userService.getUsersByConditions(keyword, gender, status, loginStatus, order, page, pageSize);
        int totalCount = userService.getUsersCountByConditions(keyword, gender, status, loginStatus);

        // 脱敏：清除密码哈希，防止泄露（用户列表接口）
        if (users != null) {
            users.forEach(u -> u.setPassword(null));
        }

        result.put("success", true);
        result.put("users", users);
        result.put("count", totalCount);
        result.put("page", page);
        result.put("pageSize", pageSize);
        
        return result;
    }

    @GetMapping("/{id}")
    @Operation(summary = "获取用户详情", description = "根据ID获取用户详细信息")
    public Map<String, Object> getUserById(@PathVariable Integer id) {
        logger.info("获取用户详情：{}", id);
        
        Map<String, Object> result = new HashMap<>();
        User user = userService.findById(id);
        
        if (user != null) {
            user.setPassword(null);   // 脱敏：清除密码哈希，防止泄露（用户详情接口）
            result.put("success", true);
            result.put("user", user);
        } else {
            result.put("success", false);
            result.put("message", "用户不存在");
        }
        
        return result;
    }

    @GetMapping("/{id}/learning-profile")
    @Operation(summary = "获取用户学习档案", description = "统计用户做题数、最后登录、打卡、题单与成长计划，供后台用户详情展示")
    public Map<String, Object> getUserLearningProfile(@PathVariable Integer id) {
        logger.info("查询用户学习档案：userId={}", id);

        Map<String, Object> result = new HashMap<>();
        User user = userService.findById(id);
        if (user == null) {
            result.put("success", false);
            result.put("message", "用户不存在");
            return result;
        }

        Long userId = id.longValue();
        Map<String, Object> profile = new LinkedHashMap<>();

        // 做题与提交统计（按题目去重）
        int submissionCount = submissionMapper.countByUserId(userId);
        int acSubmissionCount = submissionMapper.countACByUserId(userId);
        profile.put("solvedCount", submissionMapper.countSolvedProblemsByUserId(userId));
        profile.put("attemptedCount", submissionMapper.countAttemptedProblemsByUserId(userId));
        profile.put("submissionCount", submissionCount);
        profile.put("acSubmissionCount", acSubmissionCount);
        profile.put("acRate", submissionCount == 0 ? 0D : Math.round(acSubmissionCount * 1000D / submissionCount) / 10D);
        profile.put("lastSubmitTime", formatDateTime(submissionMapper.findLastSubmitTimeByUserId(userId)));

        // 最后登录时间：优先最新值，登录日志兜底
        LocalDateTime lastLogin = user.getLastLoginAt();
        LocalDateTime loginLogTime = loginLogMapper.findLastSuccessLoginTime(userId);
        if (loginLogTime != null && (lastLogin == null || loginLogTime.isAfter(lastLogin))) {
            lastLogin = loginLogTime;
        }
        profile.put("lastLoginAt", formatDateTime(lastLogin));

        // 学习打卡
        Map<String, Object> checkin = growthPlanService.getCheckinStats(userId);
        profile.put("checkinTotal", checkin.get("totalCheckins"));
        profile.put("checkinStreak", checkin.get("currentStreak"));
        profile.put("checkedInToday", checkin.get("checkedInToday"));

        // 成长计划概览
        List<Map<String, Object>> plans = growthPlanMapper.findPlanSummaries(userId);
        Map<String, Integer> planCounts = new LinkedHashMap<>();
        planCounts.put("DRAFT", 0);
        planCounts.put("ACTIVE", 0);
        planCounts.put("COMPLETED", 0);
        planCounts.put("ARCHIVED", 0);
        Map<String, Object> activePlan = null;
        for (Map<String, Object> plan : plans) {
            int totalProblems = toInt(plan.get("totalProblems"));
            int completedProblems = toInt(plan.get("completedProblems"));
            plan.put("progress", totalProblems == 0 ? 0D : Math.round(completedProblems * 1000D / totalProblems) / 10D);
            plan.put("startDate", formatDateValue(plan.get("startDate")));
            plan.put("endDate", formatDateValue(plan.get("endDate")));
            plan.put("activatedAt", formatDateTimeValue(plan.get("activatedAt")));
            plan.put("createdAt", formatDateTimeValue(plan.get("createdAt")));
            String status = Objects.toString(plan.get("status"), "");
            planCounts.merge(status, 1, Integer::sum);
            if ("ACTIVE".equals(status) && activePlan == null) {
                activePlan = plan;
            }
        }
        profile.put("plans", plans);
        profile.put("planCounts", planCounts);
        profile.put("activePlan", activePlan);

        // 题单与收藏
        List<ProblemList> lists = problemListMapper.findByUserId(userId);
        ProblemList defaultList = problemListMapper.findDefaultByUserId(userId);
        profile.put("problemListCount", lists.size());
        profile.put("favoriteCount", defaultList == null ? 0 : problemListMapper.findProblemsByListId(defaultList.getId()).size());

        result.put("success", true);
        result.put("profile", profile);
        return result;
    }

    private static String formatDateTime(LocalDateTime time) {
        return time == null ? null : time.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
    }

    /** 聚合查询返回的日期列可能是 java.sql.Date，需要统一成 yyyy-MM-dd */
    private static String formatDateValue(Object value) {
        if (value instanceof java.sql.Date date) return date.toLocalDate().format(DateTimeFormatter.ISO_LOCAL_DATE);
        if (value instanceof LocalDate date) return date.format(DateTimeFormatter.ISO_LOCAL_DATE);
        if (value instanceof LocalDateTime dateTime) return dateTime.toLocalDate().format(DateTimeFormatter.ISO_LOCAL_DATE);
        return value == null ? null : value.toString();
    }

    /** 聚合查询返回的时间列可能是 java.sql.Timestamp，需要统一成 yyyy-MM-dd HH:mm:ss */
    private static String formatDateTimeValue(Object value) {
        if (value instanceof java.sql.Timestamp timestamp) return formatDateTime(timestamp.toLocalDateTime());
        if (value instanceof LocalDateTime dateTime) return formatDateTime(dateTime);
        return value == null ? null : value.toString();
    }

    private static int toInt(Object value) {
        return value instanceof Number ? ((Number) value).intValue() : 0;
    }

    @GetMapping("/{id}/oauth-bindings")
    @Operation(summary = "查询用户的第三方账号绑定", description = "后台管理员查看指定用户绑定的 GitHub/Gitee 账号列表")
    public Map<String, Object> getUserOauthBindings(@PathVariable Integer id) {
        logger.info("查询用户第三方绑定：userId={}", id);
        Map<String, Object> result = new HashMap<>();
        List<UserOauth> bindings = oauthLoginService.listBindings(id);
        List<Map<String, Object>> list = new ArrayList<>();
        for (UserOauth b : bindings) {
            Map<String, Object> item = new HashMap<>();
            item.put("id", b.getId());
            item.put("provider", b.getProvider());
            item.put("openId", b.getOpenId());
            item.put("nickname", b.getNickname());
            item.put("avatarUrl", b.getAvatarUrl());
            item.put("loginCount", b.getLoginCount() != null ? b.getLoginCount() : 0);
            item.put("bindScene", b.getBindScene());   // 1 注册自动绑定  2 手动绑定
            item.put("createdAt", b.getCreatedAt());
            list.add(item);
        }
        result.put("success", true);
        result.put("bindings", list);
        return result;
    }

    @PostMapping
    @Operation(summary = "添加用户", description = "添加新用户")
    public Map<String, Object> addUser(@RequestBody User user) {
        logger.info("添加用户：{}", user.getUsername());
        
        Map<String, Object> result = new HashMap<>();
        
        try {
            // 检查用户名是否已存在（含已逻辑删除/注销账号，用户名永久占用）
            if (userService.findByUsernameIncludeDeleted(user.getUsername()) != null) {
                result.put("success", false);
                result.put("message", "用户名已存在");
                return result;
            }
            
            // 检查邮箱是否已存在（同上，含已删除/注销）
            if (userService.findByEmailIncludeDeleted(user.getEmail()) != null) {
                result.put("success", false);
                result.put("message", "邮箱已被使用");
                return result;
            }
            
            userService.createUser(user);
            result.put("success", true);
            result.put("message", "用户添加成功");
        } catch (Exception e) {
            logger.error("添加用户失败", e);
            result.put("success", false);
            result.put("message", "添加用户失败：" + e.getMessage());
        }
        
        return result;
    }

    @PutMapping("/{id}")
    @Operation(summary = "更新用户", description = "更新用户信息")
    public Map<String, Object> updateUser(@PathVariable Integer id, @RequestBody User user) {
        logger.info("更新用户：{}", id);
        
        Map<String, Object> result = new HashMap<>();
        
        try {
            User existingUser = userService.findById(id);
            if (existingUser == null) {
                result.put("success", false);
                result.put("message", "用户不存在");
                return result;
            }
            
            user.setId(id);
            // 字段保护：is_deleted / login_status 只能通过专用接口修改；
            // status 普通编辑仅允许 1(正常)/0(封禁)，注销(-1) 只能由用户本人走注销流程；
            // phone 为预留字段，前端暂无编辑入口，保留原值防误清空
            user.setIsDeleted(existingUser.getIsDeleted());
            user.setLoginStatus(existingUser.getLoginStatus());
            user.setPhone(existingUser.getPhone());
            if (user.getStatus() == null || (user.getStatus() != 0 && user.getStatus() != 1)) {
                user.setStatus(existingUser.getStatus());
            }
            userService.updateUser(user);
            result.put("success", true);
            result.put("message", "用户更新成功");
        } catch (Exception e) {
            logger.error("更新用户失败", e);
            result.put("success", false);
            result.put("message", "更新用户失败：" + e.getMessage());
        }
        
        return result;
    }

    @PutMapping("/{id}/status")
    @Operation(summary = "更新用户状态", description = "仅更新用户的账号状态（1:正常 0:封禁）")
    public Map<String, Object> updateUserStatus(@PathVariable Integer id, @RequestBody Map<String, Integer> body) {
        Map<String, Object> result = new HashMap<>();
        try {
            Integer status = body.get("status");
            if (status == null || (status != 0 && status != 1)) {
                result.put("success", false);
                result.put("message", "状态值无效，只能为 0（封禁）或 1（正常）");
                return result;
            }
            User existingUser = userService.findById(id);
            if (existingUser == null) {
                result.put("success", false);
                result.put("message", "用户不存在");
                return result;
            }
            userService.updateStatus(id, status);
            result.put("success", true);
            result.put("message", "用户状态更新成功");
        } catch (Exception e) {
            logger.error("更新用户状态失败", e);
            result.put("success", false);
            result.put("message", "更新失败：" + e.getMessage());
        }
        return result;
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "删除用户", description = "删除指定用户")
    public Map<String, Object> deleteUser(@PathVariable Integer id) {
        logger.info("删除用户：{}", id);
        
        Map<String, Object> result = new HashMap<>();
        
        try {
            User user = userService.findById(id);
            if (user == null) {
                result.put("success", false);
                result.put("message", "用户不存在");
                return result;
            }
            
            userService.deleteUser(id);
            result.put("success", true);
            result.put("message", "用户删除成功");
        } catch (Exception e) {
            logger.error("删除用户失败", e);
            result.put("success", false);
            result.put("message", "删除用户失败：" + e.getMessage());
        }
        
        return result;
    }

    @GetMapping("/count")
    @Operation(summary = "获取用户数量", description = "获取用户总数")
    public Map<String, Object> getUserCount() {
        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("count", userService.countUsers());
        return result;
    }

    @GetMapping("/export/json")
    @Operation(summary = "导出用户(JSON)", description = "导出所有用户数据为 JSON 格式文件（不含密码）")
    public ResponseEntity<byte[]> exportUsersAsJson() throws Exception {
        logger.info("导出用户数据为 JSON 文件");
        List<User> users = userService.getAllUsers();

        List<Map<String, Object>> safeUsers = new ArrayList<>();
        for (User u : users) {
            Map<String, Object> map = new HashMap<>();
            map.put("id", u.getId());
            map.put("username", u.getUsername());
            map.put("email", u.getEmail());
            map.put("age", u.getAge());
            map.put("gender", u.getGender());
            map.put("nickname", u.getNickname());
            map.put("avatarUrl", u.getAvatarUrl());
            map.put("loginStatus", u.getLoginStatus());
            map.put("status", u.getStatus());
            map.put("createdAt", u.getCreatedAt());
            map.put("updatedAt", u.getUpdatedAt());
            map.put("lastLoginAt", u.getLastLoginAt());
            safeUsers.add(map);
        }

        Map<String, Object> exportData = new HashMap<>();
        exportData.put("exportTime", java.time.LocalDateTime.now().toString());
        exportData.put("totalCount", safeUsers.size());
        exportData.put("users", safeUsers);

        String json = objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(exportData);
        byte[] contentBytes = json.getBytes(StandardCharsets.UTF_8);
        String filename = URLEncoder.encode("users.json", StandardCharsets.UTF_8);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"; filename*=UTF-8''" + filename)
                .contentType(MediaType.APPLICATION_JSON)
                .body(contentBytes);
    }
}