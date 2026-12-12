package com.algoviz.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class LearningVideo {
    private Long id;
    private String title;
    private String description;
    private String cover;
    private String videoUrl;
    private Integer durationMinutes;
    private String category;
    private String level;
    private Integer viewCount;
    private Integer sortOrder;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
