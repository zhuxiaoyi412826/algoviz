package com.algoviz.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ProblemVersion {
    private Long id;
    private Long problemId;
    private Integer versionNo;
    private String problemNo;
    private String title;
    private String difficulty;
    private String tags;
    private String companies;
    private String description;
    private String template;
    private String status;
    private String changeNote;
    private String createdBy;
    private Long restoredFromVersionId;
    private LocalDateTime createdAt;
}
