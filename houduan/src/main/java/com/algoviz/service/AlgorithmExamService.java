package com.algoviz.service;

import com.algoviz.dto.ChatRequest;
import com.algoviz.entity.AlgorithmExamPaper;
import com.algoviz.entity.AlgorithmExamQuestion;
import com.algoviz.entity.AlgorithmExamRecord;
import com.algoviz.entity.AlgorithmExamSubmission;
import com.algoviz.entity.OJProblem;
import com.algoviz.entity.Submission;
import com.algoviz.entity.TestCase;
import com.algoviz.mapper.AlgorithmExamMapper;
import com.algoviz.mapper.OJProblemMapper;
import com.algoviz.mapper.SubmissionMapper;
import com.algoviz.mapper.TestCaseMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

@Slf4j
@Service
public class AlgorithmExamService {

    private static final int MAX_QUESTIONS = 100;
    private static final int AI_READ_TIMEOUT_MILLIS = 120_000;
    private static final int MAX_CODE_LENGTH = 200_000;
    private static final int MAX_INPUT_LENGTH = 10_000;
    private static final Set<String> PAPER_STATUSES = Set.of("DRAFT", "PUBLISHED", "ARCHIVED");
    private static final Set<String> VISIBILITIES = Set.of("PUBLIC", "PRIVATE");

    @Autowired
    private AlgorithmExamMapper algorithmExamMapper;
    @Autowired
    private OJProblemMapper problemMapper;
    @Autowired
    private TestCaseMapper testCaseMapper;
    @Autowired
    private SubmissionMapper submissionMapper;
    @Autowired
    private SubmissionJudgeService submissionJudgeService;
    @Autowired
    private AIChatService aiChatService;
    @Autowired
    private ObjectMapper objectMapper;

    public List<AlgorithmExamPaper> userPapers(Long userId) {
        return algorithmExamMapper.findUserPapers(userId);
    }

    public List<String> tags() {
        Set<String> tags = new TreeSet<>();
        for (String value : algorithmExamMapper.findCandidateTags()) {
            if (value == null) continue;
            for (String tag : value.split(",")) {
                String trimmed = tag.trim();
                if (!trimmed.isEmpty()) tags.add(trimmed);
            }
        }
        return new ArrayList<>(tags);
    }

    public AlgorithmExamPaper userPaperDetail(Long paperId, Long userId) {
        AlgorithmExamPaper paper = loadPaper(paperId);
        if (!isUserVisible(paper, userId)) {
            throw new IllegalArgumentException("试卷不存在或未发布");
        }
        return paper;
    }

    public AlgorithmExamPaper loadPaper(Long paperId) {
        AlgorithmExamPaper paper = algorithmExamMapper.findPaperById(paperId);
        if (paper == null) throw new IllegalArgumentException("试卷不存在");
        paper.setQuestions(algorithmExamMapper.findQuestionsByPaper(paperId));
        return paper;
    }

    @Transactional(rollbackFor = Exception.class)
    public AlgorithmExamPaper createRandomPaper(Map<String, Object> body, Long userId, String userName,
                                                String visibility, String status) {
        return generatePaper(body, userId, userName, visibility, status, "RANDOM");
    }

    @Transactional(rollbackFor = Exception.class)
    public AlgorithmExamPaper createAiPaper(Map<String, Object> body, Long userId, String userName,
                                            String visibility, String status) {
        return generatePaper(body, userId, userName, visibility, status, "AI");
    }

    private AlgorithmExamPaper generatePaper(Map<String, Object> requestBody, Long userId, String userName,
                                             String visibility, String status, String source) {
        Map<String, Object> body = requestBody == null ? new LinkedHashMap<>() : requestBody;
        int easy = intValue(body.get("easyCount"), 0);
        int medium = intValue(body.get("mediumCount"), 0);
        int hard = intValue(body.get("hardCount"), 0);
        if (easy < 0 || medium < 0 || hard < 0) throw new IllegalArgumentException("各难度题数不能为负数");
        if (easy > MAX_QUESTIONS || medium > MAX_QUESTIONS || hard > MAX_QUESTIONS) {
            throw new IllegalArgumentException("单套试卷最多 " + MAX_QUESTIONS + " 题");
        }
        int total = easy + medium + hard;
        if (total <= 0) {
            total = Math.min(Math.max(intValue(body.get("count"), 10), 1), MAX_QUESTIONS);
            easy = (int) Math.round(total * 0.3);
            medium = (int) Math.round(total * 0.5);
            hard = total - easy - medium;
        }
        if (total > MAX_QUESTIONS) throw new IllegalArgumentException("单套试卷最多 " + MAX_QUESTIONS + " 题");
        List<String> knowledgePoints = knowledgePoints(body.get("knowledgePoints"));

        String[] difficulties = {"easy", "medium", "hard"};
        int[] targets = {easy, medium, hard};
        Map<String, List<AlgorithmExamQuestion>> pools = new LinkedHashMap<>();
        int candidateLimit = Math.min(Math.max(total * 5, 20), 200);
        for (String difficulty : difficulties) {
            pools.put(difficulty, new ArrayList<>(algorithmExamMapper.findCandidates(
                    difficulty, knowledgePoints, candidateLimit)));
        }

        List<AlgorithmExamQuestion> selected = new ArrayList<>();
        List<AlgorithmExamQuestion> leftovers = new ArrayList<>();
        for (int i = 0; i < difficulties.length; i++) {
            List<AlgorithmExamQuestion> pool = pools.get(difficulties[i]);
            int take = Math.min(targets[i], pool.size());
            selected.addAll(pool.subList(0, take));
            leftovers.addAll(pool.subList(take, pool.size()));
        }
        if (selected.size() < total) {
            Collections.shuffle(leftovers);
            int need = total - selected.size();
            selected.addAll(leftovers.subList(0, Math.min(need, leftovers.size())));
        }
        if (selected.isEmpty()) {
            throw new IllegalArgumentException("没有符合条件的 ACTIVE 算法题，请放宽知识点或难度条件");
        }

        List<AlgorithmExamQuestion> ordered = "AI".equals(source)
                ? arrangeByAi(body, selected, knowledgePoints) : selected;
        ordered.forEach(question -> {
            if (question.getGroupName() == null) question.setGroupName(defaultGroup(question));
        });

        int totalScore = positiveTotalScore(body.get("totalScore"), 100, ordered.size());
        AlgorithmExamPaper paper = new AlgorithmExamPaper();
        String defaultTitle = ("AI".equals(source) ? "AI 算法考试（" : "随机算法考试（") + ordered.size() + " 题）";
        paper.setTitle(textValue(body.get("title"), defaultTitle, 200));
        paper.setDescription(textValue(body.get("description"),
                "AI".equals(source) ? "由 AI 重排现有 OJ 题目并按标签分组" : "从现有 OJ 题库随机抽取", 500));
        paper.setSource(source);
        paper.setVisibility(visibility(visibility == null ? "PRIVATE" : visibility));
        paper.setStatus(status(status == null ? "PUBLISHED" : status));
        paper.setQuestionCount(ordered.size());
        paper.setTotalScore(totalScore);
        paper.setTimeLimitMinutes(timeLimit(body.get("timeLimitMinutes"), 60));
        paper.setDifficultyRatio(difficultyRatio(ordered));
        paper.setKnowledgePoints(String.join(",", knowledgePoints));
        paper.setCreatedBy(userId);
        paper.setCreatedByName(textValue(userName, null, 64));
        distributeScores(ordered, totalScore);
        persistNewPaper(paper, ordered);
        return loadPaper(paper.getId());
    }

    @Transactional(rollbackFor = Exception.class)
    public AlgorithmExamPaper createManualPaper(Map<String, Object> requestBody, Long userId, String userName) {
        Map<String, Object> body = requestBody == null ? Map.of() : requestBody;
        ManualSelection selection = manualSelection(body, 100);
        AlgorithmExamPaper paper = new AlgorithmExamPaper();
        paper.setTitle(textValue(body.get("title"), "自定义算法试卷", 200));
        paper.setDescription(textValue(body.get("description"), null, 500));
        paper.setSource("MANUAL");
        paper.setVisibility(visibility(stringValue(body.get("visibility"), "PUBLIC")));
        paper.setStatus(status(stringValue(body.get("status"), "DRAFT")));
        paper.setQuestionCount(selection.questions.size());
        paper.setTotalScore(selection.totalScore);
        paper.setTimeLimitMinutes(timeLimit(body.get("timeLimitMinutes"), 60));
        paper.setDifficultyRatio(difficultyRatio(selection.questions));
        paper.setKnowledgePoints(String.join(",", knowledgePoints(body.get("knowledgePoints"))));
        paper.setCreatedBy(userId);
        paper.setCreatedByName(textValue(userName, null, 64));
        persistNewPaper(paper, selection.questions);
        return loadPaper(paper.getId());
    }

    @Transactional(rollbackFor = Exception.class)
    public AlgorithmExamPaper updatePaper(Long paperId, Map<String, Object> requestBody) {
        AlgorithmExamPaper paper = algorithmExamMapper.findPaperById(paperId);
        if (paper == null) throw new IllegalArgumentException("试卷不存在");
        Map<String, Object> body = requestBody == null ? Map.of() : requestBody;
        ManualSelection selection = manualSelection(body, paper.getTotalScore());
        paper.setTitle(textValue(body.get("title"), paper.getTitle(), 200));
        paper.setDescription(body.get("description") == null ? paper.getDescription()
                : textValue(body.get("description"), null, 500));
        paper.setVisibility(visibility(stringValue(body.get("visibility"), paper.getVisibility())));
        paper.setStatus(status(stringValue(body.get("status"), paper.getStatus())));
        paper.setQuestionCount(selection.questions.size());
        paper.setTotalScore(selection.totalScore);
        paper.setTimeLimitMinutes(timeLimit(body.get("timeLimitMinutes"), paper.getTimeLimitMinutes()));
        paper.setDifficultyRatio(difficultyRatio(selection.questions));
        if (body.get("knowledgePoints") != null) {
            paper.setKnowledgePoints(String.join(",", knowledgePoints(body.get("knowledgePoints"))));
        }
        algorithmExamMapper.updatePaper(paper);
        algorithmExamMapper.deleteQuestionsByPaper(paperId);
        insertQuestions(paperId, selection.questions);
        return loadPaper(paperId);
    }

    private ManualSelection manualSelection(Map<String, Object> body, int defaultTotalScore) {
        List<Long> problemIds = new ArrayList<>();
        List<Integer> customScores = new ArrayList<>();
        Object questionsValue = body.get("questions");
        boolean custom = questionsValue instanceof Collection && !((Collection<?>) questionsValue).isEmpty();
        if (custom) {
            for (Object value : (Collection<?>) questionsValue) {
                if (!(value instanceof Map)) throw new IllegalArgumentException("questions 中每项必须包含 problemId 和 score");
                Map<?, ?> item = (Map<?, ?>) value;
                problemIds.add(requiredLong(item.get("problemId"), "题目ID不能为空或格式非法"));
                customScores.add(requiredPositiveInt(item.get("score"), "每题分值必须为正整数"));
            }
        } else {
            problemIds.addAll(strictLongList(body.get("questionIds")));
        }
        if (problemIds.isEmpty()) throw new IllegalArgumentException("请至少选择一道算法题");
        if (problemIds.size() > MAX_QUESTIONS) throw new IllegalArgumentException("单套试卷最多 " + MAX_QUESTIONS + " 题");
        Set<Long> distinctIds = new LinkedHashSet<>(problemIds);
        if (distinctIds.size() != problemIds.size()) throw new IllegalArgumentException("算法题不能重复选择");

        List<AlgorithmExamQuestion> valid = algorithmExamMapper.findValidProblemsByIds(problemIds);
        Map<Long, AlgorithmExamQuestion> byId = valid.stream().collect(Collectors.toMap(
                AlgorithmExamQuestion::getProblemId, q -> q, (a, b) -> a));
        if (byId.size() != problemIds.size()) {
            List<Long> invalid = problemIds.stream().filter(id -> !byId.containsKey(id)).toList();
            throw new IllegalArgumentException("以下题目不存在、非 ACTIVE 或没有测试用例：" + invalid);
        }

        List<AlgorithmExamQuestion> questions = new ArrayList<>();
        for (Long problemId : problemIds) {
            AlgorithmExamQuestion source = byId.get(problemId);
            AlgorithmExamQuestion question = new AlgorithmExamQuestion();
            question.setProblemId(problemId);
            question.setProblemNo(source.getProblemNo());
            question.setTitle(source.getTitle());
            question.setDifficulty(source.getDifficulty());
            question.setTags(source.getTags());
            question.setCompanies(source.getCompanies());
            question.setDescription(source.getDescription());
            question.setTemplate(source.getTemplate());
            question.setGroupName(defaultGroup(source));
            questions.add(question);
        }

        int totalScore;
        if (custom) {
            long sum = 0;
            for (int i = 0; i < questions.size(); i++) {
                int score = customScores.get(i);
                questions.get(i).setScore(score);
                sum += score;
            }
            if (sum > Integer.MAX_VALUE) throw new IllegalArgumentException("试卷总分过大");
            totalScore = (int) sum;
        } else {
            totalScore = positiveTotalScore(body.get("totalScore"), defaultTotalScore, questions.size());
            distributeScores(questions, totalScore);
        }
        return new ManualSelection(questions, totalScore);
    }

    private void persistNewPaper(AlgorithmExamPaper paper, List<AlgorithmExamQuestion> questions) {
        algorithmExamMapper.insertPaper(paper);
        insertQuestions(paper.getId(), questions);
    }

    private void insertQuestions(Long paperId, List<AlgorithmExamQuestion> questions) {
        for (int i = 0; i < questions.size(); i++) {
            AlgorithmExamQuestion question = questions.get(i);
            question.setPaperId(paperId);
            question.setSortOrder(i);
            if (question.getGroupName() == null || question.getGroupName().isBlank()) {
                question.setGroupName("综合");
            } else if (question.getGroupName().length() > 50) {
                question.setGroupName(question.getGroupName().substring(0, 50));
            }
            algorithmExamMapper.insertQuestion(question);
        }
    }

    private void distributeScores(List<AlgorithmExamQuestion> questions, int totalScore) {
        int count = questions.size();
        int baseScore = totalScore / count;
        for (int i = 0; i < count; i++) {
            questions.get(i).setScore(i == count - 1 ? totalScore - baseScore * (count - 1) : baseScore);
        }
    }

    public Map<String, Object> adminPapers(String keyword, String source, String status, String visibility,
                                           int page, int pageSize) {
        int safePage = Math.max(page, 1);
        int safeSize = pageSize <= 0 ? 10 : Math.min(pageSize, 50);
        List<AlgorithmExamPaper> list = algorithmExamMapper.findPapers(keyword, source, status, visibility,
                (safePage - 1) * safeSize, safeSize);
        int total = algorithmExamMapper.countPapers(keyword, source, status, visibility);
        return pageResult(list, total, safePage, safeSize);
    }

    public Map<String, Object> candidates(String keyword, String difficulty, int page, int pageSize) {
        int safePage = Math.max(page, 1);
        int safeSize = pageSize <= 0 ? 10 : Math.min(pageSize, 50);
        List<AlgorithmExamQuestion> list = algorithmExamMapper.findCandidatePage(keyword, difficulty,
                (safePage - 1) * safeSize, safeSize);
        int total = algorithmExamMapper.countCandidates(keyword, difficulty);
        return pageResult(list, total, safePage, safeSize);
    }

    public void updateStatus(Long paperId, String status) {
        if (status == null || !PAPER_STATUSES.contains(status)) throw new IllegalArgumentException("试卷状态无效");
        if (algorithmExamMapper.updatePaperStatus(paperId, status) != 1) throw new IllegalArgumentException("试卷不存在");
    }

    @Transactional(rollbackFor = Exception.class)
    public void deletePaper(Long paperId) {
        if (algorithmExamMapper.findPaperById(paperId) == null) throw new IllegalArgumentException("试卷不存在");
        algorithmExamMapper.deleteSubmissionLinksByPaper(paperId);
        algorithmExamMapper.deleteRecordsByPaper(paperId);
        algorithmExamMapper.deleteQuestionsByPaper(paperId);
        algorithmExamMapper.deletePaper(paperId);
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> startExam(Long paperId, Long userId) {
        AlgorithmExamPaper locked = algorithmExamMapper.lockPaperById(paperId);
        if (locked == null) throw new IllegalArgumentException("试卷不存在");
        AlgorithmExamPaper paper = loadPaper(paperId);
        if (!isUserVisible(paper, userId)) throw new IllegalArgumentException("试卷不存在或未发布");

        AlgorithmExamRecord record = algorithmExamMapper.findOngoingRecord(paperId, userId);
        if (record == null) {
            LocalDateTime now = LocalDateTime.now();
            record = new AlgorithmExamRecord();
            record.setPaperId(paperId);
            record.setUserId(userId);
            record.setTotalCount(paper.getQuestions().size());
            record.setStartedAt(now);
            record.setDeadlineAt(now.plusMinutes(paper.getTimeLimitMinutes()));
            algorithmExamMapper.insertRecord(record);
        }
        Map<String, Object> result = recordDetail(record.getId(), userId, false);
        result.put("recordId", record.getId());
        return result;
    }

    public Map<String, Object> runCode(Long recordId, Long userId, Map<String, Object> body) {
        AlgorithmExamRecord record = writableRecord(recordId, userId);
        Long problemId = requiredLong(body.get("problemId"), "题目ID不能为空或格式非法");
        requirePaperProblem(record.getPaperId(), problemId);
        String code = requiredCode(body.get("code"));
        String input = body.get("input") == null ? null : String.valueOf(body.get("input"));
        if (input != null && input.length() > MAX_INPUT_LENGTH) throw new IllegalArgumentException("运行输入过长");
        if (input == null || input.isEmpty()) {
            List<TestCase> testCases = testCaseMapper.findByProblemId(String.valueOf(problemId));
            if (!testCases.isEmpty()) input = testCases.get(0).getInput();
        }
        Map<String, Object> run = submissionJudgeService.executeJavaCode(code, input, problemId);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("output", run.get("output"));
        result.put("error", run.get("error"));
        result.put("status", run.get("status"));
        result.put("runtime", run.get("runtime"));
        result.put("compileError", run.get("compileError"));
        return result;
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createSubmission(Long recordId, Long userId, String username,
                                                Map<String, Object> body) {
        AlgorithmExamRecord record = writableRecord(recordId, userId);
        Long problemId = requiredLong(body.get("problemId"), "题目ID不能为空或格式非法");
        requirePaperProblem(record.getPaperId(), problemId);
        String code = requiredCode(body.get("code"));
        String language = stringValue(body.get("language"), "");
        if (!"java".equalsIgnoreCase(language)) throw new IllegalArgumentException("算法考试仅支持 Java");
        OJProblem problem = problemMapper.getProblemById(problemId);
        if (problem == null) throw new IllegalArgumentException("题目不存在");

        Submission submission = submissionJudgeService.createPendingSubmission(problem, userId, username, code, "java");
        AlgorithmExamSubmission link = new AlgorithmExamSubmission();
        link.setRecordId(recordId);
        link.setProblemId(problemId);
        link.setSubmissionId(submission.getSubmissionId());
        algorithmExamMapper.insertSubmissionLink(link);
        judgeAfterCommit(submission.getSubmissionId(), problem, code, userId);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("submissionId", submission.getSubmissionId());
        result.put("status", "PENDING");
        return result;
    }

    private void judgeAfterCommit(String submissionId, OJProblem problem, String code, Long userId) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            submissionJudgeService.judgeAsync(submissionId, problem, code, userId);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                submissionJudgeService.judgeAsync(submissionId, problem, code, userId);
            }
        });
    }

    public Map<String, Object> submissionDetail(Long recordId, String submissionId, Long userId) {
        AlgorithmExamRecord record = ownedRecord(recordId, userId);
        AlgorithmExamSubmission link = algorithmExamMapper.findSubmissionLink(record.getId(), submissionId);
        if (link == null) throw new IllegalArgumentException("提交不属于该场考试");
        Submission submission = submissionMapper.getSubmissionById(submissionId);
        if (submission == null) throw new IllegalArgumentException("提交记录不存在");
        hidePrivateSubmissionFields(submission);
        return Map.of("submission", submission);
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> submitExam(Long recordId, Long userId) {
        AlgorithmExamRecord record = lockedOwnedRecord(recordId, userId);
        if (!"ONGOING".equals(record.getStatus())) throw new IllegalArgumentException("该场考试已交卷");
        LocalDateTime now = LocalDateTime.now();
        long seconds = Math.max(0, Duration.between(record.getStartedAt(), now).getSeconds());
        record.setDurationSeconds((int) Math.min(seconds, Integer.MAX_VALUE));
        record.setSubmittedAt(now);
        algorithmExamMapper.recalculateScore(recordId);
        if (algorithmExamMapper.submitRecord(record) != 1) throw new IllegalArgumentException("该场考试已交卷");
        return recordDetail(recordId, userId, false);
    }

    public Map<String, Object> myRecords(Long userId) {
        List<AlgorithmExamRecord> records = algorithmExamMapper.findUserRecords(userId);
        for (AlgorithmExamRecord record : records) algorithmExamMapper.recalculateScore(record.getId());
        records = algorithmExamMapper.findUserRecords(userId);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("list", records);
        result.put("total", records.size());
        return result;
    }

    public Map<String, Object> recordDetail(Long recordId, Long userId, boolean admin) {
        AlgorithmExamRecord existing = algorithmExamMapper.findRecordById(recordId);
        if (existing == null) throw new IllegalArgumentException("考试记录不存在");
        if (!admin && !Objects.equals(existing.getUserId(), userId)) throw new IllegalArgumentException("无权查看该考试记录");
        algorithmExamMapper.recalculateScore(recordId);
        AlgorithmExamRecord record = algorithmExamMapper.findRecordById(recordId);
        AlgorithmExamPaper paper = loadPaper(record.getPaperId());
        List<Submission> submissions = algorithmExamMapper.findSubmissionsByRecord(recordId);
        if (!admin) submissions.forEach(AlgorithmExamService::hidePrivateSubmissionFields);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("record", record);
        result.put("paper", paper);
        result.put("submissions", submissions);
        result.put("remainingSeconds", remainingSeconds(record));
        return result;
    }

    public Map<String, Object> adminRecords(Long paperId, Long userId, String keyword, int page, int pageSize) {
        int safePage = Math.max(page, 1);
        int safeSize = pageSize <= 0 ? 10 : Math.min(pageSize, 50);
        List<AlgorithmExamRecord> list = algorithmExamMapper.findRecords(paperId, userId, keyword,
                (safePage - 1) * safeSize, safeSize);
        int total = algorithmExamMapper.countRecords(paperId, userId, keyword);
        for (AlgorithmExamRecord record : list) algorithmExamMapper.recalculateScore(record.getId());
        list = algorithmExamMapper.findRecords(paperId, userId, keyword, (safePage - 1) * safeSize, safeSize);
        return pageResult(list, total, safePage, safeSize);
    }

    private AlgorithmExamRecord ownedRecord(Long recordId, Long userId) {
        return checkRecordOwner(algorithmExamMapper.findRecordById(recordId), userId);
    }

    private AlgorithmExamRecord lockedOwnedRecord(Long recordId, Long userId) {
        return checkRecordOwner(algorithmExamMapper.lockRecordById(recordId), userId);
    }

    private AlgorithmExamRecord checkRecordOwner(AlgorithmExamRecord record, Long userId) {
        if (record == null || !Objects.equals(record.getUserId(), userId)) {
            throw new IllegalArgumentException("考试记录不存在或无权访问");
        }
        return record;
    }

    private AlgorithmExamRecord writableRecord(Long recordId, Long userId) {
        AlgorithmExamRecord record = lockedOwnedRecord(recordId, userId);
        if (!"ONGOING".equals(record.getStatus())) throw new IllegalArgumentException("该场考试已交卷，不能继续运行或提交");
        if (record.getDeadlineAt() == null || LocalDateTime.now().isAfter(record.getDeadlineAt())) {
            throw new IllegalArgumentException("考试已截止，不能继续运行或提交，请交卷结算");
        }
        return record;
    }

    private AlgorithmExamQuestion requirePaperProblem(Long paperId, Long problemId) {
        AlgorithmExamQuestion question = algorithmExamMapper.findPaperProblem(paperId, problemId);
        if (question == null) throw new IllegalArgumentException("题目不属于该试卷");
        return question;
    }

    private static void hidePrivateSubmissionFields(Submission submission) {
        submission.setJudgeLog(null);
        submission.setErrorMessage(null);
    }

    private long remainingSeconds(AlgorithmExamRecord record) {
        if (!"ONGOING".equals(record.getStatus()) || record.getDeadlineAt() == null) return 0;
        return Math.max(0, Duration.between(LocalDateTime.now(), record.getDeadlineAt()).getSeconds());
    }

    private boolean isUserVisible(AlgorithmExamPaper paper, Long userId) {
        return "PUBLISHED".equals(paper.getStatus())
                && ("PUBLIC".equals(paper.getVisibility()) || Objects.equals(userId, paper.getCreatedBy()));
    }

    private List<AlgorithmExamQuestion> arrangeByAi(Map<String, Object> body, List<AlgorithmExamQuestion> selected,
                                                     List<String> knowledgePoints) {
        Map<Long, AlgorithmExamQuestion> byId = selected.stream().collect(Collectors.toMap(
                AlgorithmExamQuestion::getProblemId, q -> q, (a, b) -> a));
        try {
            List<Map<String, Object>> candidates = selected.stream().map(question -> {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("id", question.getProblemId());
                item.put("problemNo", question.getProblemNo());
                item.put("title", question.getTitle());
                item.put("difficulty", question.getDifficulty());
                item.put("tags", question.getTags());
                item.put("companies", question.getCompanies());
                return item;
            }).collect(Collectors.toList());
            String prompt = "请把下面的算法题按知识点分组，并给出合理的考试作答顺序。\n"
                    + "只能使用给定题目 ID，不能新增、删除或编造题目，且每个 ID 必须且只能出现一次。\n"
                    + "只输出一个 JSON 对象，不要输出 Markdown：\n"
                    + "{\"title\":\"试卷标题\",\"groups\":[{\"name\":\"分组名\",\"questionIds\":[1,2]}]}\n"
                    + "用户要求的知识点：" + (knowledgePoints.isEmpty() ? "不限" : String.join("、", knowledgePoints)) + "\n"
                    + "题目列表：" + objectMapper.writeValueAsString(candidates);
            String content = callAi(new ChatRequest(Arrays.asList(
                    new ChatRequest.Message("system", "你是算法组卷老师，必须严格遵守题目 ID 约束，只输出 JSON。"),
                    new ChatRequest.Message("user", prompt))));
            JsonNode root = objectMapper.readTree(extractJson(content));
            JsonNode groups = root.path("groups");
            if (!groups.isArray() || groups.isEmpty()) throw new IllegalStateException("AI 未返回题目分组");

            List<AlgorithmExamQuestion> result = new ArrayList<>();
            Set<Long> used = new HashSet<>();
            for (JsonNode group : groups) {
                String name = group.path("name").asText("综合");
                if (name.length() > 50) name = name.substring(0, 50);
                JsonNode ids = group.path("questionIds");
                if (!ids.isArray()) throw new IllegalStateException("AI 分组缺少 questionIds");
                for (JsonNode idNode : ids) {
                    long id = new java.math.BigDecimal(idNode.asText()).longValueExact();
                    AlgorithmExamQuestion question = byId.get(id);
                    if (question == null || !used.add(id)) throw new IllegalStateException("AI 返回了非法或重复题目 ID");
                    question.setGroupName(name);
                    result.add(question);
                }
            }
            for (AlgorithmExamQuestion question : selected) {
                if (used.add(question.getProblemId())) {
                    question.setGroupName(defaultGroup(question));
                    result.add(question);
                }
            }
            if (body.get("title") == null || String.valueOf(body.get("title")).isBlank()) {
                String aiTitle = root.path("title").asText("");
                if (!aiTitle.isBlank()) body.put("title", aiTitle.length() > 200 ? aiTitle.substring(0, 200) : aiTitle);
            }
            return result;
        } catch (Exception e) {
            log.warn("AI 算法组卷失败，使用本地分组兜底：{}", e.getMessage());
            selected.forEach(question -> question.setGroupName(defaultGroup(question)));
            return selected;
        }
    }

    private String callAi(ChatRequest request) {
        HttpURLConnection connection = null;
        try {
            connection = aiChatService.chat(request, false, AI_READ_TIMEOUT_MILLIS);
            int code = connection.getResponseCode();
            InputStream stream = code >= 200 && code < 300 ? connection.getInputStream() : connection.getErrorStream();
            String response = stream == null ? "" : new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))
                    .lines().collect(Collectors.joining());
            if (code < 200 || code >= 300) throw new IllegalStateException("AI 服务调用失败");
            JsonNode root = objectMapper.readTree(response);
            String content = root.path("choices").path(0).path("message").path("content").asText("");
            if (content.isBlank()) throw new IllegalStateException("AI 未返回内容");
            return content;
        } catch (Exception e) {
            throw new IllegalStateException("AI 服务暂时不可用：" + e.getMessage());
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private String defaultGroup(AlgorithmExamQuestion question) {
        if (question.getTags() != null && !question.getTags().isBlank()) return question.getTags().split(",")[0].trim();
        return "综合";
    }

    private String extractJson(String content) {
        int start = content.indexOf('{');
        int end = content.lastIndexOf('}');
        if (start < 0 || end <= start) return "{}";
        return content.substring(start, end + 1);
    }

    private int positiveTotalScore(Object value, int defaultValue, int questionCount) {
        int totalScore = intValue(value, defaultValue);
        if (totalScore < questionCount) throw new IllegalArgumentException("总分不能小于题目数量，以保证每题至少 1 分");
        return totalScore;
    }

    private int timeLimit(Object value, int defaultValue) {
        return Math.min(Math.max(intValue(value, defaultValue), 5), 300);
    }

    private int intValue(Object value, int defaultValue) {
        if (value == null) return defaultValue;
        if (value instanceof Number) return ((Number) value).intValue();
        try {
            return Integer.parseInt(String.valueOf(value).trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private int requiredPositiveInt(Object value, String message) {
        if (value == null) throw new IllegalArgumentException(message);
        try {
            int result = new java.math.BigDecimal(String.valueOf(value).trim()).intValueExact();
            if (result <= 0) throw new IllegalArgumentException(message);
            return result;
        } catch (NumberFormatException | ArithmeticException e) {
            throw new IllegalArgumentException(message);
        }
    }

    private Long requiredLong(Object value, String message) {
        if (value == null) throw new IllegalArgumentException(message);
        try {
            long result = new java.math.BigDecimal(String.valueOf(value).trim()).longValueExact();
            if (result <= 0) throw new IllegalArgumentException(message);
            return result;
        } catch (NumberFormatException | ArithmeticException e) {
            throw new IllegalArgumentException(message);
        }
    }

    private List<Long> strictLongList(Object value) {
        if (!(value instanceof Collection)) return new ArrayList<>();
        List<Long> result = new ArrayList<>();
        for (Object item : (Collection<?>) value) result.add(requiredLong(item, "题目ID不能为空或格式非法"));
        return result;
    }

    private List<String> knowledgePoints(Object value) {
        List<String> result = new ArrayList<>();
        if (value instanceof Collection) {
            for (Object item : (Collection<?>) value) addString(result, item);
        } else if (value != null) {
            for (String item : String.valueOf(value).split(",")) addString(result, item);
        }
        if (String.join(",", result).length() > 500) throw new IllegalArgumentException("知识点总长度不能超过500个字符");
        return result;
    }

    private void addString(List<String> result, Object item) {
        if (item == null) return;
        String text = String.valueOf(item).trim();
        if (!text.isEmpty() && !result.contains(text)) result.add(text);
    }

    private String requiredCode(Object value) {
        String code = value == null ? null : String.valueOf(value);
        if (code == null || code.isBlank()) throw new IllegalArgumentException("代码不能为空");
        if (code.length() > MAX_CODE_LENGTH) throw new IllegalArgumentException("代码长度不能超过200000个字符");
        return code;
    }

    private String textValue(Object value, String defaultValue, int maxLength) {
        String text = value == null ? defaultValue : String.valueOf(value).trim();
        if (text != null && text.isEmpty()) text = defaultValue;
        if (text != null && text.length() > maxLength) throw new IllegalArgumentException("文本长度不能超过" + maxLength + "个字符");
        return text;
    }

    private String stringValue(Object value, String defaultValue) {
        if (value == null || String.valueOf(value).isBlank()) return defaultValue;
        return String.valueOf(value).trim();
    }

    private String visibility(String value) {
        String visibility = stringValue(value, "PUBLIC").toUpperCase();
        if (!VISIBILITIES.contains(visibility)) throw new IllegalArgumentException("试卷可见性无效");
        return visibility;
    }

    private String status(String value) {
        String status = stringValue(value, "DRAFT").toUpperCase();
        if (!PAPER_STATUSES.contains(status)) throw new IllegalArgumentException("试卷状态无效");
        return status;
    }

    private String difficultyRatio(List<AlgorithmExamQuestion> questions) {
        int easy = 0;
        int medium = 0;
        int hard = 0;
        for (AlgorithmExamQuestion question : questions) {
            if ("easy".equals(question.getDifficulty())) easy++;
            else if ("medium".equals(question.getDifficulty())) medium++;
            else if ("hard".equals(question.getDifficulty())) hard++;
        }
        return "简单" + easy + " / 中等" + medium + " / 困难" + hard;
    }

    private Map<String, Object> pageResult(List<?> list, int total, int page, int pageSize) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("list", list);
        result.put("total", total);
        result.put("page", page);
        result.put("pageSize", pageSize);
        return result;
    }

    private static class ManualSelection {
        private final List<AlgorithmExamQuestion> questions;
        private final int totalScore;

        private ManualSelection(List<AlgorithmExamQuestion> questions, int totalScore) {
            this.questions = questions;
            this.totalScore = totalScore;
        }
    }
}
