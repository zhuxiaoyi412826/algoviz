package com.algoviz.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

@Data
public class GrowthPlanRequest {
    private String title;
    private String goal;
    private String source;
    private LocalDate startDate;
    private Integer durationDays;
    private Integer dailyProblemCount;
    @JsonAlias("dailyMinutes")
    private Integer dailyLearningMinutes;
    private List<Long> problemIds;
    private List<Phase> phases;
    private List<Day> days;
    private List<ChatRequest.Message> messages;

    @Data
    public static class Phase {
        private Integer startDay;
        private Integer endDay;
        private String title;
        private String learningContent;
    }

    @Data
    public static class Day {
        private Integer dayNumber;
        private String title;
        private String learningContent;
        private List<Long> problemIds;
    }
}
