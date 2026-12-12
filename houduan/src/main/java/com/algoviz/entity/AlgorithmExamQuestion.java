package com.algoviz.entity;

import lombok.Data;

@Data
public class AlgorithmExamQuestion {
    private Long id;
    private Long paperId;
    private Long problemId;
    private Integer sortOrder;
    private Integer score;
    private String groupName;

    private String problemNo;
    private String title;
    private String difficulty;
    private String tags;
    private String companies;
    private String description;
    private String template;
}
