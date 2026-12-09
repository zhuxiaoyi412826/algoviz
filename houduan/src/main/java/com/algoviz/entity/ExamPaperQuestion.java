package com.algoviz.entity;

import lombok.Data;

@Data
public class ExamPaperQuestion {
    private Long id;
    private Long paperId;
    private Long questionId;
    private Integer sortOrder;
    private Integer score;
    private String groupName;

    // 关联题目信息（查询时填充，不入库）
    private String problemNo;
    private String title;
    private String difficulty;
    private String tags;
    private String category;
    private String description;
    private String solution;
}
