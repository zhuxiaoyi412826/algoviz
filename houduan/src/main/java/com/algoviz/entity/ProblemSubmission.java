package com.algoviz.entity;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户题目投稿：只提交题面，后台审核通过后由管理员补充测试用例并上线。
 */
@Data
@Schema(description = "用户题目投稿")
public class ProblemSubmission {

    @Schema(description = "主键ID")
    private Long id;

    @Schema(description = "类型：OJ / INTERVIEW")
    private String type;

    @Schema(description = "题目标题")
    private String title;

    @Schema(description = "难度：easy/medium/hard")
    private String difficulty;

    @Schema(description = "标签，英文逗号分隔")
    private String tags;

    @Schema(description = "面试题分类（仅 INTERVIEW）")
    private String category;

    @Schema(description = "题面（Markdown）")
    private String description;

    @Schema(description = "输入格式（Markdown）")
    private String inputFormat;

    @Schema(description = "输出格式（Markdown）")
    private String outputFormat;

    @Schema(description = "代码模板（仅 OJ）")
    private String codeTemplate;

    @Schema(description = "参考答案（仅 INTERVIEW，可空）")
    private String solution;

    @Schema(description = "投稿用户ID")
    private Long userId;

    @Schema(description = "投稿用户名")
    private String username;

    @Schema(description = "状态：PENDING/PASSED/REJECTED")
    private String status;

    @Schema(description = "审核意见")
    private String reviewComment;

    @Schema(description = "审核人")
    private String reviewedBy;

    @Schema(description = "审核时间")
    private LocalDateTime reviewedAt;

    @Schema(description = "通过后生成的题目ID")
    private Long targetId;

    @Schema(description = "投稿时间")
    private LocalDateTime createdAt;

    @Schema(description = "更新时间")
    private LocalDateTime updatedAt;
}
