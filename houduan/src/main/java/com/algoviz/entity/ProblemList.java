package com.algoviz.entity;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class ProblemList {
    private Long id;
    private Long userId;
    private String name;
    private String description;
    private Boolean isDefault;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<OJProblem> problems;
}
