package com.workilnk.notification;

import java.time.LocalDate;
import java.util.List;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.workilnk.application.ApplicationRepository;
import com.workilnk.task.Task;
import com.workilnk.task.TaskRepository;
import com.workilnk.task.TaskStatus;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Component
@RequiredArgsConstructor
@Slf4j
public class DeadlineAlertScheduler {

    private final TaskRepository taskRepository;
    private final ApplicationRepository applicationRepository;
    private final NotificationService notificationService;

    // Run every hour
    @Scheduled(fixedDelay = 3600000)
    public void checkDeadlines() {
        LocalDate today    = LocalDate.now();
        LocalDate tomorrow = today.plusDays(1);

        // Find POSTED tasks whose endDate is today or tomorrow (deadline near)
        List<Task> urgentTasks = taskRepository
            .findByStatusAndEndDateBetween(TaskStatus.POSTED, today, tomorrow);

        for (Task task : urgentTasks) {
            int activeApplications = applicationRepository.countActiveByTaskId(task.getId());
            if (activeApplications == 0) {
                log.info("Deadline alert for task {}: {}", task.getId(), task.getTitle());
                notificationService.notifyDeadlineAlert(
                    task.getPostedBy(),
                    task.getId(),
                    task.getTitle()
                );
                // Also send email
                notificationService.sendDeadlineEmail(task.getPostedBy(), task.getTitle(), task.getEndDate().toString());
            }
        }
    }
}