package com.algoviz.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ProblemReport {
    private Long id;
    private Long problemId;
    private Long userId;
    private String type;
    private String description;
    private String status;
    private String adminReply;
    private String handledBy;
    private LocalDateTime handledAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private String problemNo;
    private String problemTitle;
}
