package com.algoviz.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class GrowthPlanDayProblem {
    private Long id;
    private Long dayId;
    private Long problemId;
    private Integer sortOrder;
    private Boolean isCore;
    private String status;
    private LocalDateTime acceptedAt;
    private String problemNo;
    private String title;
    private String difficulty;
}
