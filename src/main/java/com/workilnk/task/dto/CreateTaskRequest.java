package com.workilnk.task.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.workilnk.task.TaskCategory;
import com.workilnk.task.TaskPriority;

import lombok.Data;

@Data
public class CreateTaskRequest {

    private String title;
    private String description;

    private TaskCategory category;
    private TaskPriority priority;

    // Location
    private String fromLocation;   // optional
    private String toLocation;     // mandatory
    private Double toLat;          // latitude of work location
    private Double toLng;          // longitude of work location

    // Budget range
    private BigDecimal minBudget;
    private BigDecimal maxBudget;

    // Date range
    private LocalDate startDate;
    private LocalDate endDate;

    // Optional time window (for same-day tasks)
    private String startTime;   // optional
    private String endTime;     // optional

    // Instant task flag (like Rapido - first applicant auto-assigned)
    private Boolean instantTask;

    // Category / time specific details
    private TaskDetailsRequest details;
}