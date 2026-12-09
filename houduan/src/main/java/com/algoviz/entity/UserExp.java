package com.algoviz.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class UserExp {
    private Long userId;
    private Integer totalExp;
    private Integer level;
    private LocalDateTime updatedAt;
}
