package com.algoviz.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class OJSolutionIncentive {
    private Long id;
    private Long solutionId;
    private Long userId;
    private Integer coinAmount;
    private LocalDateTime createdAt;
}
