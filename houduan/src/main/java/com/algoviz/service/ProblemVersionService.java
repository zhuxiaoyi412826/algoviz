package com.algoviz.service;

import com.algoviz.common.enums.ErrorCode;
import com.algoviz.common.exception.BusinessException;
import com.algoviz.entity.OJProblem;
import com.algoviz.entity.ProblemVersion;
import com.algoviz.mapper.OJProblemMapper;
import com.algoviz.mapper.ProblemVersionMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class ProblemVersionService {
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final ProblemVersionMapper versionMapper;
    private final OJProblemMapper problemMapper;

    public List<ProblemVersion> list(Long problemId) {
        requireProblem(problemId);
        return versionMapper.findByProblemId(problemId);
    }

    public ProblemVersion get(Long problemId, Long versionId) {
        ProblemVersion version = versionMapper.findByIdAndProblemId(versionId, problemId);
        if (version == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "题目版本不存在");
        }
        return version;
    }

    @Transactional(rollbackFor = Exception.class)
    public ProblemVersion createSnapshot(Long problemId, String changeNote, String createdBy) {
        OJProblem current = lockCurrentProblem(problemId);
        return insertSnapshot(current, changeNote, createdBy, null);
    }

    @Transactional(rollbackFor = Exception.class)
    public ProblemVersion ensureCurrentVersion(Long problemId) {
        OJProblem current = lockCurrentProblem(problemId);
        ProblemVersion latest = versionMapper.findLatest(problemId);
        if (latest != null && matchesCurrentProblem(latest, current)) {
            return latest;
        }
        String note = latest == null ? "现有题目初始快照" : "提交时补充当前题目快照";
        return insertSnapshot(current, note, "SYSTEM", null);
    }

    @Transactional(rollbackFor = Exception.class)
    public ProblemVersion rollback(Long problemId, Long versionId, String operator, String changeNote) {
        lockCurrentProblem(problemId);
        ProblemVersion source = get(problemId, versionId);

        OJProblem restored = new OJProblem();
        restored.setId(problemId);
        restored.setProblemNo(source.getProblemNo());
        restored.setTitle(source.getTitle());
        restored.setDifficulty(source.getDifficulty());
        restored.setTags(source.getTags());
        restored.setCompanies(source.getCompanies());
        restored.setDescription(source.getDescription());
        restored.setTemplate(source.getTemplate());
        restored.setStatus(source.getStatus());
        restored.setUpdatedAt(LocalDateTime.now().format(TIME_FORMATTER));
        problemMapper.updateProblem(restored);

        OJProblem current = problemMapper.getProblemById(problemId);
        String note = "回滚到 v" + source.getVersionNo();
        if (changeNote != null && !changeNote.trim().isEmpty()) {
            note += "：" + changeNote.trim();
        }
        if (note.length() > 500) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "版本备注不能超过500个字符");
        }
        return insertSnapshot(current, note, operator, source.getId());
    }

    public Map<String, Object> diff(Long problemId, String from, String to) {
        ProblemVersion fromVersion = resolveVersionReference(problemId, from);
        ProblemVersion toVersion = resolveVersionReference(problemId, to);
        List<Map<String, Object>> changes = new ArrayList<>();
        addDiff(changes, "problemNo", fromVersion.getProblemNo(), toVersion.getProblemNo());
        addDiff(changes, "title", fromVersion.getTitle(), toVersion.getTitle());
        addDiff(changes, "difficulty", fromVersion.getDifficulty(), toVersion.getDifficulty());
        addDiff(changes, "tags", fromVersion.getTags(), toVersion.getTags());
        addDiff(changes, "companies", fromVersion.getCompanies(), toVersion.getCompanies());
        addDiff(changes, "description", fromVersion.getDescription(), toVersion.getDescription());
        addDiff(changes, "template", fromVersion.getTemplate(), toVersion.getTemplate());
        addDiff(changes, "status", fromVersion.getStatus(), toVersion.getStatus());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("fromVersion", fromVersion);
        result.put("toVersion", toVersion);
        result.put("changes", changes);
        return result;
    }

    private OJProblem lockCurrentProblem(Long problemId) {
        if (problemId == null || versionMapper.lockProblem(problemId) == null) {
            throw new BusinessException(ErrorCode.PROBLEM_NOT_FOUND);
        }
        return problemMapper.getProblemById(problemId);
    }

    private OJProblem requireProblem(Long problemId) {
        OJProblem problem = problemId == null ? null : problemMapper.getProblemById(problemId);
        if (problem == null) {
            throw new BusinessException(ErrorCode.PROBLEM_NOT_FOUND);
        }
        return problem;
    }

    private ProblemVersion insertSnapshot(OJProblem problem, String changeNote,
                                          String createdBy, Long restoredFromVersionId) {
        Integer maxVersionNo = versionMapper.findMaxVersionNo(problem.getId());
        ProblemVersion version = new ProblemVersion();
        version.setProblemId(problem.getId());
        version.setVersionNo(maxVersionNo == null ? 1 : maxVersionNo + 1);
        version.setProblemNo(problem.getProblemNo());
        version.setTitle(problem.getTitle());
        version.setDifficulty(problem.getDifficulty());
        version.setTags(problem.getTags());
        version.setCompanies(problem.getCompanies());
        version.setDescription(problem.getDescription());
        version.setTemplate(problem.getTemplate());
        version.setStatus(problem.getStatus());
        version.setChangeNote(changeNote);
        version.setCreatedBy(createdBy == null || createdBy.trim().isEmpty() ? "SYSTEM" : createdBy.trim());
        version.setRestoredFromVersionId(restoredFromVersionId);
        versionMapper.insert(version);
        return version;
    }

    private boolean matchesCurrentProblem(ProblemVersion version, OJProblem problem) {
        return Objects.equals(version.getProblemNo(), problem.getProblemNo())
                && Objects.equals(version.getTitle(), problem.getTitle())
                && Objects.equals(version.getDifficulty(), problem.getDifficulty())
                && Objects.equals(version.getTags(), problem.getTags())
                && Objects.equals(nullToEmpty(version.getCompanies()), nullToEmpty(problem.getCompanies()))
                && Objects.equals(version.getDescription(), problem.getDescription())
                && Objects.equals(version.getTemplate(), problem.getTemplate())
                && Objects.equals(version.getStatus(), problem.getStatus());
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private ProblemVersion resolveVersionReference(Long problemId, String reference) {
        String value = reference == null ? "" : reference.trim();
        if (value.isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "版本参数不能为空");
        }
        boolean versionNoReference = value.startsWith("v") || value.startsWith("V");
        String number = versionNoReference ? value.substring(1) : value;
        long parsed;
        try {
            parsed = Long.parseLong(number);
        } catch (NumberFormatException e) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "版本参数应为版本ID或v版本号");
        }

        ProblemVersion version = null;
        if (!versionNoReference) {
            version = versionMapper.findByIdAndProblemId(parsed, problemId);
        }
        if (version == null && parsed <= Integer.MAX_VALUE && parsed >= 0) {
            version = versionMapper.findByVersionNo(problemId, (int) parsed);
        }
        if (version == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "题目版本不存在: " + reference);
        }
        return version;
    }

    private void addDiff(List<Map<String, Object>> changes, String field, Object from, Object to) {
        if (Objects.equals(from, to)) {
            return;
        }
        Map<String, Object> change = new LinkedHashMap<>();
        change.put("field", field);
        change.put("from", from);
        change.put("to", to);
        changes.add(change);
    }
}
