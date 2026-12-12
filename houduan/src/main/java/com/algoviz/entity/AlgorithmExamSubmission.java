package com.algoviz.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class AlgorithmExamSubmission {
    private Long id;
    private Long recordId;
    private Long problemId;
    private String submissionId;
    private LocalDateTime createdAt;
}
