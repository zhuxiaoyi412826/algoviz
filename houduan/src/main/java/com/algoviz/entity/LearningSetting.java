package com.algoviz.entity;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Data
public class LearningSetting {
    private Long userId;
    private Boolean emailEnabled;
    private LocalTime reminderTime;
    private LocalDate lastReminderDate;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
