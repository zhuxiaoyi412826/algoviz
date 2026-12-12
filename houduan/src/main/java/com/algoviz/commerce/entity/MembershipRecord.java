package com.algoviz.commerce.entity;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class MembershipRecord {
    private Long id;
    private Long userId;
    private Long planId;
    private LocalDateTime startsAt;
    private LocalDateTime endsAt;
    private String status;
    private String sourceType;
    private String sourceId;
    private LocalDateTime createdAt;
    private LocalDateTime revokedAt;
}
