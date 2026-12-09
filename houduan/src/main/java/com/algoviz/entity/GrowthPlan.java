package com.algoviz.entity;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
public class GrowthPlan {
    private Long id;
    private Long userId;
    private String title;
    private String goal;
    private String status;
    private String source;
    private LocalDate startDate;
    private LocalDate endDate;
    private Integer durationDays;
    private Integer dailyProblemCount;
    private Integer dailyLearningMinutes;
    private LocalDateTime activatedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Integer completedDays;
    private Integer completedProblems;
    private Integer totalProblems;
    private Double progress;
    private List<GrowthPlanDay> days = new ArrayList<>();
}
