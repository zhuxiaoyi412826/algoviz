package com.algoviz.entity;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class DailyProblemEntry {
    private Long id;
    private Long problemId;
    private LocalDate problemDate;
    private String createdBy;
    private LocalDateTime createdAt;
    private String problemNo;
    private String title;
    private String difficulty;
    private String status;
}
