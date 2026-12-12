package com.algoviz.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class LearningCourseSubscription {
    private Long id;
    private Long courseId;
    private Long userId;
    private Long lastChapterId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
