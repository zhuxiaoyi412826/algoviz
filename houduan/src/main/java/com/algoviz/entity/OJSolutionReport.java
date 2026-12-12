package com.algoviz.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class OJSolutionReport {
    private Long id;
    private Long solutionId;
    private Long userId;
    private String type;
    private String description;
    private String status;
    private String adminReply;
    private String handledBy;
    private LocalDateTime handledAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private String solutionTitle;
    private Long problemId;
    private String problemTitle;
    private String reporterName;
    private Long authorId;
    private String authorName;
}
