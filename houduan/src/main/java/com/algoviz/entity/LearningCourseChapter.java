package com.algoviz.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class LearningCourseChapter {
    private Long id;
    private Long courseId;
    private Integer chapterNo;
    private String title;
    private String content;
    private Integer isFree;
    private Integer sortOrder;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
