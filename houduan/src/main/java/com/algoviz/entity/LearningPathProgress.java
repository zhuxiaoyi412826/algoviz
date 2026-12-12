package com.algoviz.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class LearningPathProgress {
    private Long id;
    private Long pathId;
    private Long userId;
    private Long problemId;
    private String status;
    private LocalDateTime acceptedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
