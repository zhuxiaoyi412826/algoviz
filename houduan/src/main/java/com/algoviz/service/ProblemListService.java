package com.algoviz.service;

import com.algoviz.common.enums.ErrorCode;
import com.algoviz.common.exception.BusinessException;
import com.algoviz.entity.ProblemList;
import com.algoviz.mapper.OJProblemMapper;
import com.algoviz.mapper.ProblemListMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ProblemListService {
    public static final String DEFAULT_LIST_NAME = "默认收藏夹";

    private final ProblemListMapper problemListMapper;
    private final OJProblemMapper problemMapper;

    @Transactional(rollbackFor = Exception.class)
    public List<ProblemList> list(Long userId) {
        ensureDefaultList(userId);
        List<ProblemList> lists = problemListMapper.findByUserId(userId);
        lists.forEach(this::loadProblems);
        return lists;
    }

    @Transactional(rollbackFor = Exception.class)
    public ProblemList create(Long userId, String name, String description) {
        ensureDefaultList(userId);
        ProblemList list = new ProblemList();
        list.setUserId(userId);
        list.setName(validateName(name));
        list.setDescription(validateDescription(description));
        list.setIsDefault(false);
        try {
            problemListMapper.insert(list);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ErrorCode.CONFLICT, "题单名称已存在");
        }
        return loadProblems(list);
    }

    @Transactional(rollbackFor = Exception.class)
    public ProblemList update(Long userId, Long id, String name, String description) {
        ProblemList list = requireOwnedList(userId, id);
        String newName = list.getName();
        if (name != null) {
            newName = validateName(name);
        }
        if (Boolean.TRUE.equals(list.getIsDefault()) && !list.getName().equals(newName)) {
            throw new BusinessException(ErrorCode.CONFLICT, "默认收藏夹不可改名");
        }
        list.setName(newName);
        list.setDescription(validateDescription(description));
        try {
            problemListMapper.update(list);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ErrorCode.CONFLICT, "题单名称已存在");
        }
        return loadProblems(list);
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long userId, Long id) {
        ProblemList list = requireOwnedList(userId, id);
        if (Boolean.TRUE.equals(list.getIsDefault())) {
            throw new BusinessException(ErrorCode.CONFLICT, "默认收藏夹不可删除");
        }
        problemListMapper.deleteItems(id);
        problemListMapper.deleteByIdAndUserId(id, userId);
    }

    @Transactional(rollbackFor = Exception.class)
    public ProblemList addProblem(Long userId, Long listId, Long problemId) {
        ProblemList list = requireOwnedList(userId, listId);
        requireProblem(problemId);
        problemListMapper.insertItem(listId, problemId);
        return loadProblems(list);
    }

    @Transactional(rollbackFor = Exception.class)
    public ProblemList removeProblem(Long userId, Long listId, Long problemId) {
        ProblemList list = requireOwnedList(userId, listId);
        problemListMapper.deleteItem(listId, problemId);
        return loadProblems(list);
    }

    @Transactional(rollbackFor = Exception.class)
    public ProblemList favorite(Long userId, Long problemId) {
        requireProblem(problemId);
        ProblemList list = ensureDefaultList(userId);
        problemListMapper.insertItem(list.getId(), problemId);
        return list;
    }

    @Transactional(rollbackFor = Exception.class)
    public ProblemList unfavorite(Long userId, Long problemId) {
        ProblemList list = ensureDefaultList(userId);
        problemListMapper.deleteItem(list.getId(), problemId);
        return list;
    }

    private ProblemList ensureDefaultList(Long userId) {
        ProblemList list = problemListMapper.findDefaultByUserId(userId);
        if (list == null) {
            problemListMapper.insertDefault(userId, DEFAULT_LIST_NAME);
            list = problemListMapper.findDefaultByUserId(userId);
        }
        if (list == null) {
            throw new BusinessException(ErrorCode.CONFLICT, "默认收藏夹初始化失败，请检查是否存在同名题单");
        }
        return list;
    }

    private ProblemList requireOwnedList(Long userId, Long id) {
        ProblemList list = problemListMapper.findByIdAndUserId(id, userId);
        if (list == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "题单不存在或无权操作");
        }
        return list;
    }

    private void requireProblem(Long problemId) {
        if (problemMapper.getProblemById(problemId) == null) {
            throw new BusinessException(ErrorCode.PROBLEM_NOT_FOUND);
        }
    }

    private ProblemList loadProblems(ProblemList list) {
        list.setProblems(problemListMapper.findProblemsByListId(list.getId()));
        return list;
    }

    private String validateName(String name) {
        String value = name == null ? "" : name.trim();
        if (value.isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "题单名称不能为空");
        }
        if (value.length() > 100) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "题单名称不能超过100个字符");
        }
        return value;
    }

    private String validateDescription(String description) {
        if (description == null) {
            return null;
        }
        String value = description.trim();
        if (value.length() > 500) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "题单描述不能超过500个字符");
        }
        return value.isEmpty() ? null : value;
    }
}
