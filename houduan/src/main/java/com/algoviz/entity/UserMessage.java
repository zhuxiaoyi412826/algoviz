package com.algoviz.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class UserMessage {
    private Long id;
    private Long userId;
    private String type;
    private String title;
    private String content;
    private String link;
    private Boolean isRead;
    private LocalDateTime createdAt;
}
