package com.algoviz.entity;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class AlgorithmExamPaper {
    private Long id;
    private String title;
    private String description;
    private String source;
    private String visibility;
    private Integer questionCount;
    private Integer totalScore;
    private String difficultyRatio;
    private String knowledgePoints;
    private Integer timeLimitMinutes;
    private String status;
    private Long createdBy;
    private String createdByName;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<AlgorithmExamQuestion> questions;
}
