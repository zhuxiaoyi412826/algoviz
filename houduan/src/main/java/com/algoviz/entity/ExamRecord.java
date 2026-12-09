package com.algoviz.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ExamRecord {
    private Long id;
    private Long paperId;
    private Long userId;
    private String status;
    private String answersJson;
    private Integer answeredCount;
    private Integer totalCount;
    private Integer durationSeconds;
    private LocalDateTime startedAt;
    private LocalDateTime submittedAt;

    // 关联信息（查询时填充，不入库）
    private String paperTitle;
    private String username;
    private String nickname;
}
