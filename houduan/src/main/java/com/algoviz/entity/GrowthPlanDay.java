package com.algoviz.entity;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
public class GrowthPlanDay {
    private Long id;
    private Long planId;
    private Integer dayNumber;
    private LocalDate taskDate;
    private String title;
    private String learningContent;
    private String status;
    private LocalDateTime completedAt;
    private List<GrowthPlanDayProblem> problems = new ArrayList<>();
}
