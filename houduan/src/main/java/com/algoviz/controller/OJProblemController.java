package com.algoviz.controller;

import com.algoviz.commerce.CommerceSession;
import com.algoviz.commerce.service.EntitlementService;
import com.algoviz.dto.AIGenerateProblemResponse;
import com.algoviz.dto.BatchAddProblemsRequest;
import com.algoviz.dto.BatchAddProblemsResponse;
import com.algoviz.entity.OJProblem;
import com.algoviz.entity.PageResult;
import com.algoviz.know.api.dto.KnowSearchResult;
import com.algoviz.know.api.dto.KnowSearchResultItem;
import com.algoviz.mapper.OJProblemMapper;
import com.algoviz.mapper.SubmissionMapper;
import com.algoviz.service.AlgorithmVectorService;
import com.algoviz.service.ExcelImportService;
import com.algoviz.service.MdImportService;
import com.algoviz.service.JsonImportService;
import com.algoviz.service.OJProblemService;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import cn.dev33.satoken.annotation.SaCheckLogin;

@RestController
@RequestMapping("/api/problems")
@Tag(name = "题目管理", description = "OJ题目相关接口")
public class OJProblemController {

    private static final Logger logger = LoggerFactory.getLogger(OJProblemController.class);

    @Autowired
    private OJProblemService problemService;

    @Autowired
    private OJProblemMapper ojProblemMapper;

    @Autowired
    private SubmissionMapper submissionMapper;

    @Autowired
    private AlgorithmVectorService algorithmVectorService;

    @Autowired
    private ExcelImportService excelImportService;

    @Autowired
    private MdImportService mdImportService;

    @Autowired
    private JsonImportService jsonImportService;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private EntitlementService entitlementService;

    /**
     * 获取题目列表（分页+排序）
     * 默认只返回 ACTIVE 状态的题目
     */
    @GetMapping
    @Operation(summary = "获取题目列表", description = "分页获取题目，支持排序和筛选")
    public Map<String, Object> getProblems(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String difficulty,
            @RequestParam(required = false) String company,
            @RequestParam(required = false) Integer isVip,
            @RequestParam(required = false, defaultValue = "asc") String sort,
            @RequestParam(required = false, defaultValue = "id") String sortBy,
            @RequestParam(required = false, defaultValue = "1") int page,
            @RequestParam(required = false, defaultValue = "20") int size) {
        
        logger.info("获取题目列表 - keyword={}, difficulty={}, company={}, isVip={}, sort={}, sortBy={}, page={}, size={}",
            keyword, difficulty, company, isVip, sort, sortBy, page, size);
        
        Map<String, Object> result = new HashMap<>();
        
        // 使用数据库层面的分页查询（只返回 ACTIVE 状态）
        PageResult<OJProblem> pageResult = problemService.getProblemsByPage(
            keyword, difficulty, company, "ACTIVE", isVip, sort, sortBy, page, size
        );
        for (OJProblem problem : pageResult.getList()) {
            if (problem.getIsVip() != null && problem.getIsVip() == 1) {
                problem.setDescription(null);
                problem.setTemplate(null);
            }
        }

        result.put("success", true);
        result.put("problems", pageResult.getList());
        result.put("total", pageResult.getTotal());
        result.put("page", pageResult.getPage());
        result.put("size", pageResult.getSize());
        result.put("totalPages", pageResult.getTotalPages());
        
        return result;
    }

    /**
     * 获取所有题目（含禁用状态，用于后台管理）
     */
    @SaCheckLogin
    @GetMapping("/all")
    @Operation(summary = "获取所有题目(含禁用)", description = "分页获取所有题目，包括已禁用的")
    public Map<String, Object> getAllProblems(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String difficulty,
            @RequestParam(required = false) String company,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Integer isVip,
            @RequestParam(required = false, defaultValue = "asc") String sort,
            @RequestParam(required = false, defaultValue = "id") String sortBy,
            @RequestParam(required = false, defaultValue = "1") int page,
            @RequestParam(required = false, defaultValue = "20") int size) {
        logger.info("获取所有题目 - keyword={}, difficulty={}, company={}, status={}, isVip={}, sort={}, sortBy={}, page={}, size={}",
            keyword, difficulty, company, status, isVip, sort, sortBy, page, size);
        
        Map<String, Object> result = new HashMap<>();
        
        // 使用数据库层面的分页查询
        PageResult<OJProblem> pageResult = problemService.getProblemsByPage(
            keyword, difficulty, company, status, isVip, sort, sortBy, page, size
        );

        result.put("success", true);
        result.put("problems", pageResult.getList());
        result.put("total", pageResult.getTotal());
        result.put("page", pageResult.getPage());
        result.put("size", pageResult.getSize());
        result.put("totalPages", pageResult.getTotalPages());
        
        return result;
    }

    @GetMapping("/companies")
    @Operation(summary = "获取企业分类", description = "返回各企业及其上线题目数量")
    public Map<String, Object> getCompanies() {
        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("companies", buildCompanyStats(ojProblemMapper.getProblemsByStatus("ACTIVE")));
        return result;
    }

    @GetMapping("/admin/stats")
    @Operation(summary = "OJ运营统计", description = "统计提交、通过率、通过人数、企业及难度分布")
    public Map<String, Object> getAdminStats() {
        int totalSubmissions = submissionMapper.countAll();
        int acceptedSubmissions = submissionMapper.countAllAC();

        Map<String, Object> stats = new HashMap<>();
        stats.put("totalProblems", ojProblemMapper.countProblems());
        stats.put("totalSubmissions", totalSubmissions);
        stats.put("acceptedSubmissions", acceptedSubmissions);
        stats.put("acceptedUsers", submissionMapper.countAllAcceptedUsers());
        stats.put("overallAcRate", calculateAcRate(acceptedSubmissions, totalSubmissions));

        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("stats", stats);
        result.put("companies", buildCompanyStats(ojProblemMapper.getAllProblems()));
        result.put("difficultyStats", submissionMapper.getDifficultyStatistics());
        return result;
    }

    @GetMapping("/{id}/stats")
    @Operation(summary = "获取题目统计", description = "实时统计题目提交数、通过率与通过人数")
    public Map<String, Object> getProblemStats(@PathVariable Long id) {
        Map<String, Object> result = new HashMap<>();
        if (ojProblemMapper.findById(id) == null) {
            result.put("success", false);
            result.put("message", "题目不存在");
            return result;
        }

        int submissionCount = submissionMapper.countByProblemId(id);
        int acceptedSubmissionCount = submissionMapper.countACByProblemId(id);
        Map<String, Object> stats = new HashMap<>();
        stats.put("problemId", id);
        stats.put("submissionCount", submissionCount);
        stats.put("acceptedSubmissionCount", acceptedSubmissionCount);
        stats.put("acceptedCount", submissionMapper.countAcceptedUsersByProblemId(id));
        stats.put("acRate", calculateAcRate(acceptedSubmissionCount, submissionCount));
        result.put("success", true);
        result.put("stats", stats);
        return result;
    }

    @GetMapping("/{id}/similar")
    @Operation(summary = "相似题推荐", description = "优先按语义向量推荐，向量服务不可用时按标签和难度降级")
    public Map<String, Object> getSimilarProblems(
            @PathVariable Long id,
            @RequestParam(required = false, defaultValue = "5") int limit) {
        Map<String, Object> result = new HashMap<>();
        OJProblem current = ojProblemMapper.findById(id);
        if (current == null) {
            result.put("success", false);
            result.put("message", "题目不存在");
            return result;
        }

        int safeLimit = Math.max(1, Math.min(limit, 10));
        List<Map<String, Object>> similar = new ArrayList<>();
        Set<Long> addedIds = new HashSet<>();
        addedIds.add(id);

        String query = current.getTitle() + " "
                + (current.getTags() == null ? "" : current.getTags()) + " "
                + (current.getCompanies() == null ? "" : current.getCompanies());
        try {
            KnowSearchResult searchResult = algorithmVectorService.search(
                    query, Math.min(50, Math.max(safeLimit * 3, 10)), null);
            if (searchResult.getItems() != null) {
                for (KnowSearchResultItem item : searchResult.getItems()) {
                    if (similar.size() >= safeLimit) break;
                    try {
                        Long candidateId = Long.valueOf(item.getId());
                        if (addedIds.contains(candidateId)) continue;
                        OJProblem candidate = ojProblemMapper.findById(candidateId);
                        if (candidate != null && "ACTIVE".equals(candidate.getStatus())) {
                            similar.add(toSimilarProblem(candidate, item.getScore()));
                            addedIds.add(candidateId);
                        }
                    } catch (Exception ignored) {
                        // 忽略无效向量记录，继续处理其它推荐结果
                    }
                }
            }
        } catch (Exception e) {
            logger.warn("相似题向量检索失败，降级为标签推荐: {}", e.getMessage());
        }

        if (similar.size() < safeLimit) {
            appendFallbackSimilarProblems(current, safeLimit, similar, addedIds);
        }

        result.put("success", true);
        result.put("problems", similar);
        result.put("total", similar.size());
        return result;
    }

    private void appendFallbackSimilarProblems(OJProblem current, int limit,
                                               List<Map<String, Object>> similar, Set<Long> addedIds) {
        List<OJProblem> candidates = new ArrayList<>();
        for (OJProblem candidate : ojProblemMapper.getProblemsByStatus("ACTIVE")) {
            if (!addedIds.contains(candidate.getId()) && similarityScore(current, candidate) > 0) {
                candidates.add(candidate);
            }
        }
        candidates.sort(Comparator
                .comparingDouble((OJProblem p) -> similarityScore(current, p)).reversed()
                .thenComparing(OJProblem::getId));
        for (OJProblem candidate : candidates) {
            if (similar.size() >= limit) break;
            similar.add(toSimilarProblem(candidate, null));
            addedIds.add(candidate.getId());
        }
    }

    private double similarityScore(OJProblem source, OJProblem candidate) {
        Set<String> sourceTags = splitLabels(source.getTags());
        Set<String> candidateTags = splitLabels(candidate.getTags());
        double score = sourceTags.stream().filter(candidateTags::contains).count() * 3.0;
        if (source.getDifficulty() != null && source.getDifficulty().equals(candidate.getDifficulty())) {
            score += 2.0;
        }
        Set<String> sourceCompanies = splitLabels(source.getCompanies());
        Set<String> candidateCompanies = splitLabels(candidate.getCompanies());
        score += sourceCompanies.stream().filter(candidateCompanies::contains).count();
        return score;
    }

    private Set<String> splitLabels(String value) {
        Set<String> labels = new HashSet<>();
        if (value != null && !value.trim().isEmpty()) {
            for (String label : value.split(",")) {
                String normalized = label.trim();
                if (!normalized.isEmpty()) labels.add(normalized);
            }
        }
        return labels;
    }

    private Map<String, Object> toSimilarProblem(OJProblem problem, Double score) {
        Map<String, Object> row = new HashMap<>();
        row.put("id", problem.getId());
        row.put("problemNo", problem.getProblemNo());
        row.put("title", problem.getTitle());
        row.put("difficulty", problem.getDifficulty());
        row.put("tags", problem.getTags());
        row.put("companies", problem.getCompanies());
        row.put("submissionCount", problem.getSubmissionCount());
        row.put("acceptedCount", problem.getAcceptedCount());
        row.put("acRate", problem.getAcRate());
        if (score != null) row.put("score", Math.round(score * 1000) / 1000.0);
        return row;
    }

    private List<Map<String, Object>> buildCompanyStats(List<OJProblem> problems) {
        Map<String, Integer> counts = new HashMap<>();
        for (OJProblem problem : problems) {
            for (String company : splitLabels(problem.getCompanies())) {
                counts.put(company, counts.getOrDefault(company, 0) + 1);
            }
        }
        List<Map<String, Object>> rows = new ArrayList<>();
        counts.forEach((name, count) -> {
            Map<String, Object> row = new HashMap<>();
            row.put("name", name);
            row.put("count", count);
            rows.add(row);
        });
        rows.sort((a, b) -> {
            int byCount = Integer.compare((Integer) b.get("count"), (Integer) a.get("count"));
            return byCount != 0 ? byCount : String.valueOf(a.get("name")).compareTo(String.valueOf(b.get("name")));
        });
        return rows;
    }

    private double calculateAcRate(int acceptedSubmissions, int totalSubmissions) {
        return totalSubmissions == 0 ? 0.0
                : Math.round(acceptedSubmissions * 10000.0 / totalSubmissions) / 100.0;
    }

    @GetMapping("/{id}")
    @Operation(summary = "获取题目详情", description = "根据ID获取题目详细信息")
    public Map<String, Object> getProblemById(@PathVariable String id, HttpServletRequest request) {
        logger.info("获取题目详情：{}", id);
        
        Map<String, Object> result = new HashMap<>();
        OJProblem problem = problemService.getProblemById(id);
        
        if (problem != null) {
            boolean locked = !entitlementService.hasProblemAccess(CommerceSession.userId(request), problem.getId());
            if (locked) {
                problem.setDescription(null);
                problem.setTemplate(null);
            }
            result.put("success", true);
            result.put("locked", locked);
            result.put("problem", problem);
        } else {
            result.put("success", false);
            result.put("message", "题目不存在");
        }
        
        return result;
    }

    @GetMapping("/by-no/{problemNo}")
    @Operation(summary = "按题号获取题目", description = "根据题号获取题目详细信息")
    public Map<String, Object> getProblemByNo(@PathVariable String problemNo, HttpServletRequest request) {
        logger.info("获取题目：{}", problemNo);
        
        Map<String, Object> result = new HashMap<>();
        OJProblem problem = problemService.getProblemByNo(problemNo);
        
        if (problem != null) {
            boolean locked = !entitlementService.hasProblemAccess(CommerceSession.userId(request), problem.getId());
            if (locked) {
                problem.setDescription(null);
                problem.setTemplate(null);
            }
            result.put("success", true);
            result.put("locked", locked);
            result.put("problem", problem);
        } else {
            result.put("success", false);
            result.put("message", "题目不存在");
        }
        
        return result;
    }

    /**
     * 语义搜索题目：输入自然语言（题目名称/标签/描述），
     * 通过 Qdrant 向量库检索最相近的题目，再按题目 id 回查 MySQL 返回完整信息。
     */
    @PostMapping("/semantic-search")
    @Operation(summary = "语义搜索题目", description = "基于 Qdrant 向量库按语义检索题目，返回相近题目列表")
    public Map<String, Object> semanticSearch(@RequestBody Map<String, Object> body) {
        logger.info("语义搜索：{}", body);
        Map<String, Object> result = new HashMap<>();
        String query = body.get("query") == null ? "" : String.valueOf(body.get("query")).trim();
        int topK = body.get("topK") == null ? 10 : Integer.parseInt(String.valueOf(body.get("topK")));
        if (query.isEmpty()) {
            result.put("success", false);
            result.put("message", "搜索内容不能为空");
            return result;
        }
        if (topK <= 0 || topK > 50) {
            topK = 10;
        }
        try {
            KnowSearchResult r = algorithmVectorService.search(query, topK, null);
            List<Map<String, Object>> problems = new ArrayList<>();
            if (r.getItems() != null) {
                for (KnowSearchResultItem item : r.getItems()) {
                    String algorithmId = item.getId();
                    double score = item.getScore();
                    if (algorithmId == null || algorithmId.isBlank() || "null".equals(algorithmId)) {
                        continue;
                    }
                    try {
                        OJProblem p = ojProblemMapper.findById(Long.parseLong(algorithmId));
                        if (p != null) {
                            Map<String, Object> row = new HashMap<>();
                            row.put("id", p.getId());
                            row.put("problemNo", p.getProblemNo());
                            row.put("title", p.getTitle());
                            row.put("difficulty", p.getDifficulty());
                            row.put("tags", p.getTags());
                            row.put("companies", p.getCompanies());
                            row.put("description", p.getIsVip() != null && p.getIsVip() == 1 ? null : p.getDescription());
                            row.put("isVip", p.getIsVip());
                            row.put("submissionCount", p.getSubmissionCount());
                            row.put("acceptedCount", p.getAcceptedCount());
                            row.put("acRate", p.getAcRate());
                            row.put("score", Math.round(score * 1000) / 1000.0);
                            problems.add(row);
                        }
                    } catch (Exception ignored) {
                        // 单条查询失败跳过
                    }
                }
            }
            result.put("success", true);
            result.put("problems", problems);
            result.put("total", problems.size());
            return result;
        } catch (Exception e) {
            logger.warn("语义搜索失败: {}", e.getMessage());
            result.put("success", false);
            result.put("message", "向量检索服务未启动");
            return result;
        }
    }

    @PostMapping
    @Operation(summary = "添加题目", description = "添加新的OJ题目")
    public Map<String, Object> addProblem(@RequestBody OJProblem problem) {
        logger.info("添加题目：{}", problem.getTitle());
        
        Map<String, Object> result = new HashMap<>();
        
        try {
            problemService.addProblem(problem);
            result.put("success", true);
            result.put("message", "题目添加成功");
        } catch (Exception e) {
            logger.error("添加题目失败", e);
            result.put("success", false);
            result.put("message", "添加题目失败：" + e.getMessage());
        }
        
        return result;
    }

    @PutMapping("/{id}")
    @Operation(summary = "更新题目", description = "更新题目信息")
    public Map<String, Object> updateProblem(@PathVariable String id, @RequestBody OJProblem problem) {
        logger.info("更新题目：{}", id);

        Map<String, Object> result = new HashMap<>();

        try {
            problem.setId(Long.valueOf(id));
            problemService.updateProblem(problem);
            result.put("success", true);
            result.put("message", "题目更新成功");
        } catch (Exception e) {
            logger.error("更新题目失败", e);
            result.put("success", false);
            result.put("message", "更新题目失败：" + e.getMessage());
        }
        
        return result;
    }

    @PutMapping("/{id}/status")
    @Operation(summary = "切换题目状态", description = "仅更新题目上线/下线状态")
    public Map<String, Object> updateStatus(@PathVariable String id, @RequestBody java.util.Map<String, String> body) {
        String status = body.get("status");
        logger.info("切换题目状态：id={}, status={}", id, status);

        Map<String, Object> result = new HashMap<>();
        if (status == null || (!"ACTIVE".equals(status) && !"INACTIVE".equals(status))) {
            result.put("success", false);
            result.put("message", "状态值非法，仅支持 ACTIVE / INACTIVE");
            return result;
        }

        try {
            boolean ok = problemService.updateStatus(id, status);
            result.put("success", ok);
            result.put("message", ok ? "状态切换成功" : "题目不存在");
        } catch (Exception e) {
            logger.error("切换题目状态失败", e);
            result.put("success", false);
            result.put("message", "切换状态失败：" + e.getMessage());
        }
        return result;
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "删除题目", description = "删除指定题目")
    public Map<String, Object> deleteProblem(@PathVariable String id) {
        logger.info("删除题目：{}", id);
        
        Map<String, Object> result = new HashMap<>();
        
        try {
            problemService.deleteProblem(id);
            result.put("success", true);
            result.put("message", "题目删除成功");
        } catch (Exception e) {
            logger.error("删除题目失败", e);
            result.put("success", false);
            result.put("message", "删除题目失败：" + e.getMessage());
        }
        
        return result;
    }

    @GetMapping("/stats")
    @Operation(summary = "获取统计信息", description = "获取题目统计信息")
    public Map<String, Object> getStats() {
        logger.info("获取题目统计");
        
        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("total", problemService.countProblems());
        result.put("easy", problemService.countByDifficulty("easy"));
        result.put("medium", problemService.countByDifficulty("medium"));
        result.put("hard", problemService.countByDifficulty("hard"));

        return result;
    }

    /**
     * 批量添加题目（专供「AI 生成题目 → 批量入库」流程）
     * 流程：前端把 AI 生成的若干道题（含人工二次编辑）→ 一次性提交 → 后端写入数据库
     */
    @SaCheckLogin
    @PostMapping("/batch")
    @Operation(summary = "批量添加题目", description = "把 AI 生成的若干道题批量入库")
    public BatchAddProblemsResponse batchAddProblems(@RequestBody BatchAddProblemsRequest request) {
        BatchAddProblemsResponse response = new BatchAddProblemsResponse();
        try {
            return batchAddProblemsInternal(request, response);
        } catch (Exception e) {
            logger.error("批量入库方法整体异常", e);
            response.setSuccess(false);
            response.setMessage("批量入库异常：" + e.getMessage());
            response.setSuccessCount(0);
            response.setFailedCount(request.getProblems() == null ? 0 : request.getProblems().size());
            response.setFailedReasons(new java.util.ArrayList<>(java.util.Arrays.asList(e.getMessage())));
            return response;
        }
    }

    private BatchAddProblemsResponse batchAddProblemsInternal(BatchAddProblemsRequest request, BatchAddProblemsResponse response) {
        logger.info("批量添加 {} 道题目", request.getProblems() == null ? 0 : request.getProblems().size());

        List<String> failedReasons = new ArrayList<>();
        int successCount = 0;
        int failedCount = 0;

        if (request.getProblems() == null || request.getProblems().isEmpty()) {
            response.setSuccess(false);
            response.setMessage("题目列表为空");
            response.setSuccessCount(0);
            response.setFailedCount(0);
            response.setFailedReasons(failedReasons);
            return response;
        }

        boolean overwrite = request.getOverwriteOnConflict() != null && request.getOverwriteOnConflict();

        for (int i = 0; i < request.getProblems().size(); i++) {
            AIGenerateProblemResponse.GeneratedProblem gp = request.getProblems().get(i);
            try {
                // 校验必填
                if (gp.getTitle() == null || gp.getTitle().trim().isEmpty()) {
                    failedCount++;
                    failedReasons.add("第 " + (i + 1) + " 道：标题为空");
                    continue;
                }

                // 智能题号策略：
                //   1. 如果 AI 传了题号 + 数据库无冲突 → 用 AI 的
                //   2. 如果题号为空 / 冲突且不覆盖 → 重新生成（最大+1）
                //   3. 如果题号冲突且 overwrite=true → 走更新流程
                String originalNo = gp.getProblemNo();
                OJProblem existing = null;
                String finalNo = null;

                if (originalNo != null && !originalNo.trim().isEmpty()) {
                    existing = problemService.getProblemByNo(originalNo);
                    if (existing != null && !overwrite) {
                        // 题号冲突且不覆盖 → 智能重新分配
                        finalNo = problemService.generateNextProblemNo();
                        logger.info("第 {} 道：题号 {} 冲突，自动分配新题号 {}", i + 1, originalNo, finalNo);
                    } else {
                        finalNo = originalNo;
                    }
                } else {
                    // 题号为空 → 智能生成
                    finalNo = problemService.generateNextProblemNo();
                }
                gp.setProblemNo(finalNo);

                // 组装入库结构
                OJProblem p = new OJProblem();
                if (existing != null) {
                    p.setId(existing.getId());
                }
                // id 不设，让 DB 自增（新增场景）；更新场景用已有 id
                p.setProblemNo(finalNo);
                p.setTitle(gp.getTitle());
                p.setDifficulty(gp.getDifficulty() == null ? "medium" : gp.getDifficulty());
                p.setTags(gp.getTags() == null ? "" : gp.getTags());
                // 把 AI 返回的 description 拼成结构化 Markdown
                p.setDescription(buildFullDescription(gp));
                p.setTemplate(gp.getTemplate() == null ? "" : gp.getTemplate());
                p.setStatus("ACTIVE");
                p.setSubmissionCount(0);
                p.setAcRate(0.0);
                p.setCreatedAt(java.time.LocalDateTime.now().toString());
                p.setUpdatedAt(p.getCreatedAt());

                if (existing != null) {
                    problemService.updateProblem(p);
                } else {
                    problemService.addProblem(p);
                }
                successCount++;

            } catch (Exception e) {
                failedCount++;
                failedReasons.add("第 " + (i + 1) + " 道：" + e.getMessage());
                logger.error("批量入库失败（第 {} 道）", i + 1, e);
            }
        }

        response.setSuccess(successCount > 0);
        response.setMessage("成功 " + successCount + " 道，失败 " + failedCount + " 道");
        response.setSuccessCount(successCount);
        response.setFailedCount(failedCount);
        response.setFailedReasons(failedReasons);
        return response;
    }
    /**
     * 把 AI 生成的字段拼成完整的 Markdown 描述
     */
    private String buildFullDescription(AIGenerateProblemResponse.GeneratedProblem gp) {
        StringBuilder sb = new StringBuilder();
        if (gp.getDescription() != null) sb.append(gp.getDescription()).append("\n\n");
        if (gp.getInputFormat() != null && !gp.getInputFormat().isEmpty()) {
            sb.append("**输入格式**\n\n").append(gp.getInputFormat()).append("\n\n");
        }
        if (gp.getOutputFormat() != null && !gp.getOutputFormat().isEmpty()) {
            sb.append("**输出格式**\n\n").append(gp.getOutputFormat()).append("\n\n");
        }
        if (gp.getSampleInput() != null && !gp.getSampleInput().isEmpty()) {
            sb.append("**样例输入**\n\n```\n").append(gp.getSampleInput()).append("\n```\n\n");
        }
        if (gp.getSampleOutput() != null && !gp.getSampleOutput().isEmpty()) {
            sb.append("**样例输出**\n\n```\n").append(gp.getSampleOutput()).append("\n```\n\n");
        }
        if (gp.getHint() != null && !gp.getHint().isEmpty()) {
            sb.append("**解题提示**\n\n").append(gp.getHint()).append("\n");
        }
        return sb.toString().trim();
    }

    /**
     * Excel 批量导入题目
     * 接收 .xlsx 文件，解析后批量入库
     *
     * @param file 题目 Excel 文件（必填列：题号、标题、难度）
     * @param overwriteOnConflict 题号冲突时是否覆盖（默认 false，自动重新分配）
     */
    @PostMapping("/import-excel")
    @Operation(summary = "Excel 批量导入题目", description = "上传 .xlsx 文件批量入库")
    public BatchAddProblemsResponse importFromExcel(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "overwriteOnConflict", defaultValue = "false") boolean overwriteOnConflict) {
        logger.info("收到 Excel 导入请求：filename={}, size={} bytes, overwrite={}",
                file.getOriginalFilename(), file.getSize(), overwriteOnConflict);
        return excelImportService.importFromExcel(file, overwriteOnConflict);
    }

    /**
     * Markdown 批量导入题目
     * 接收 .md 文件，解析后批量入库
     */
    @SaCheckLogin
    @PostMapping("/import-md")
    @Operation(summary = "MD 批量导入题目", description = "上传 .md 文件批量入库")
    public BatchAddProblemsResponse importFromMd(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "overwriteOnConflict", defaultValue = "false") boolean overwriteOnConflict) {
        logger.info("收到 MD 导入请求：filename={}, size={} bytes, overwrite={}",
                file.getOriginalFilename(), file.getSize(), overwriteOnConflict);
        return mdImportService.importFromMd(file, overwriteOnConflict);
    }

    /**
     * JSON 批量导入题目
     * 接收 .json 文件，解析后批量入库
     */
    @SaCheckLogin
    @PostMapping("/import-json")
    @Operation(summary = "JSON 批量导入题目", description = "上传 .json 文件批量入库")
    public BatchAddProblemsResponse importFromJson(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "overwriteOnConflict", defaultValue = "false") boolean overwriteOnConflict) {
        logger.info("收到 JSON 导入请求：filename={}, size={} bytes, overwrite={}",
                file.getOriginalFilename(), file.getSize(), overwriteOnConflict);
        return jsonImportService.importFromJson(file, overwriteOnConflict);
    }

    /**
     * 导出题目为 SQL 文件
     */
    @SaCheckLogin
    @GetMapping("/export/sql")
    @Operation(summary = "导出题目(SQL)", description = "将所有题目导出为 SQL INSERT 语句文件")
    public ResponseEntity<byte[]> exportAsSql() throws IOException {
        logger.info("导出题目为 SQL 文件");
        List<OJProblem> problems = problemService.getAllProblems("asc", "id");

        StringBuilder sb = new StringBuilder();
        sb.append("-- OJ 题目数据导出\n");
        sb.append("-- 导出时间: ").append(java.time.LocalDateTime.now()).append("\n");
        sb.append("-- 题目数量: ").append(problems.size()).append("\n\n");
        sb.append("CREATE TABLE IF NOT EXISTS `oj_problem` (\n");
        sb.append("  `id` BIGINT NOT NULL AUTO_INCREMENT,\n");
        sb.append("  `problem_no` VARCHAR(32) NOT NULL,\n");
        sb.append("  `title` VARCHAR(255) NOT NULL,\n");
        sb.append("  `difficulty` VARCHAR(16) NOT NULL DEFAULT 'medium',\n");
        sb.append("  `tags` VARCHAR(255) DEFAULT '',\n");
        sb.append("  `companies` VARCHAR(500) NOT NULL DEFAULT '',\n");
        sb.append("  `description` MEDIUMTEXT,\n");
        sb.append("  `template` MEDIUMTEXT,\n");
        sb.append("  `status` VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',\n");
        sb.append("  `submission_count` INT NOT NULL DEFAULT 0,\n");
        sb.append("  `accepted_count` INT NOT NULL DEFAULT 0,\n");
        sb.append("  `ac_rate` DOUBLE NOT NULL DEFAULT 0,\n");
        sb.append("  `created_at` DATETIME NOT NULL,\n");
        sb.append("  `updated_at` DATETIME NOT NULL,\n");
        sb.append("  PRIMARY KEY (`id`),\n");
        sb.append("  UNIQUE KEY `uk_problem_no` (`problem_no`)\n");
        sb.append(") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;\n\n");

        for (OJProblem p : problems) {
            sb.append("INSERT INTO `oj_problem` (`problem_no`, `title`, `difficulty`, `tags`, `companies`, `description`, `template`, `status`, `submission_count`, `accepted_count`, `ac_rate`, `created_at`, `updated_at`) VALUES\n");
            sb.append("('")
              .append(escapeSql(p.getProblemNo())).append("', '")
              .append(escapeSql(p.getTitle())).append("', '")
              .append(escapeSql(p.getDifficulty())).append("', '")
              .append(escapeSql(p.getTags())).append("', '")
              .append(escapeSql(p.getCompanies())).append("', '")
              .append(escapeSql(p.getDescription())).append("', '")
              .append(escapeSql(p.getTemplate())).append("', '")
              .append(escapeSql(p.getStatus())).append("', ")
              .append(p.getSubmissionCount() != null ? p.getSubmissionCount() : 0).append(", ")
              .append(p.getAcceptedCount() != null ? p.getAcceptedCount() : 0).append(", ")
              .append(p.getAcRate() != null ? p.getAcRate() : 0.0).append(", '")
              .append(escapeSql(p.getCreatedAt())).append("', '")
              .append(escapeSql(p.getUpdatedAt())).append("');\n");
        }

        String content = sb.toString();
        byte[] contentBytes = content.getBytes(StandardCharsets.UTF_8);
        String filename = URLEncoder.encode("oj_problems.sql", StandardCharsets.UTF_8);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"; filename*=UTF-8''" + filename)
                .contentType(MediaType.parseMediaType("application/sql; charset=UTF-8"))
                .body(contentBytes);
    }

    /**
     * 导出题目为 JSON 文件
     */
    @SaCheckLogin
    @GetMapping("/export/json")
    @Operation(summary = "导出题目(JSON)", description = "将所有题目导出为 JSON 格式文件")
    public ResponseEntity<byte[]> exportAsJson() throws IOException {
        logger.info("导出题目为 JSON 文件");
        List<OJProblem> problems = problemService.getAllProblems("asc", "id");

        Map<String, Object> exportData = new HashMap<>();
        exportData.put("exportTime", java.time.LocalDateTime.now().toString());
        exportData.put("totalCount", problems.size());
        exportData.put("problems", problems);

        String json = objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(exportData);
        byte[] contentBytes = json.getBytes(StandardCharsets.UTF_8);
        String filename = URLEncoder.encode("oj_problems.json", StandardCharsets.UTF_8);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"; filename*=UTF-8''" + filename)
                .contentType(MediaType.APPLICATION_JSON)
                .body(contentBytes);
    }

    /**
     * 转义 SQL 字符串中的特殊字符
     */
    private String escapeSql(String value) {
        if (value == null) return "";
        return value.replace("\\", "\\\\")
                .replace("'", "\\'")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }
}