package com.algoviz.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class UserFeed {
    private Long id;
    private String eventType;
    private Long actorId;
    private String actorName;
    private String actorAvatar;
    private Long targetId;
    private String title;
    private Long problemId;
    private LocalDateTime createdAt;
}
