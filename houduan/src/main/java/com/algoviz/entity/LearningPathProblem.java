package com.algoviz.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class LearningPathProblem {
    private Long id;
    private Long pathId;
    private Long problemId;
    private String stage;
    private Integer sortOrder;
    private LocalDateTime createdAt;
}
