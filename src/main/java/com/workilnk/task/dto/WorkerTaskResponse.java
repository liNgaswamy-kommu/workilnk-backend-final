package com.workilnk.task.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.workilnk.application.ApplicationStatus;
import com.workilnk.task.TaskPriority;
import com.workilnk.task.TaskStatus;

import lombok.Data;

@Data
public class WorkerTaskResponse {

    private Long taskId;
    private String title;
    private String category;

    // TASK DETAILS
    private String fromLocation;
    private String toLocation;
    private BigDecimal minBudget;
    private BigDecimal maxBudget;
    private LocalDate startDate;
    private LocalDate endDate;
    private String startTime;
    private String endTime;
    private String completionTime;
    private Integer numberOfDays;

    private TaskPriority priority;
    private Boolean instantTask;

    private TaskStatus taskStatus;
    private ApplicationStatus applicationStatus;

    // APPLICATION DETAILS
    private Long applicationId;
    private BigDecimal bidAmount;
    private String message;
    private int reapplyCount;

    private String postedByName;
}