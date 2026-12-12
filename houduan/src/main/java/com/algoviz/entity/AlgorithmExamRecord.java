package com.algoviz.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class AlgorithmExamRecord {
    private Long id;
    private Long paperId;
    private Long userId;
    private String status;
    private Integer score;
    private Integer acceptedCount;
    private Integer totalCount;
    private Integer durationSeconds;
    private LocalDateTime startedAt;
    private LocalDateTime deadlineAt;
    private LocalDateTime submittedAt;

    private String paperTitle;
    private String username;
    private String nickname;
}
