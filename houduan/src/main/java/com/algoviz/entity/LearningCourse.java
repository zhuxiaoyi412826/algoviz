package com.algoviz.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class LearningCourse {
    private Long id;
    private String title;
    private String subtitle;
    private String summary;
    private String cover;
    private String category;
    private String level;
    private String author;
    private Integer isFree;
    private Integer priceCoin;
    private Integer chapterCount;
    private Integer subscriberCount;
    private Integer viewCount;
    private Integer sortOrder;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
