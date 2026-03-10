package com.workilnk.application;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.workilnk.application.dto.ApplicationListResponse;
import com.workilnk.application.dto.ApplyTaskRequest;
import com.workilnk.exception.BadRequestException;
import com.workilnk.exception.ResourceNotFoundException;
import com.workilnk.exception.UnauthorizedException;
import com.workilnk.notification.NotificationService;
import com.workilnk.task.Task;
import com.workilnk.task.TaskRepository;
import com.workilnk.task.TaskStatus;
import com.workilnk.user.User;
import com.workilnk.user.UserRepository;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ApplicationService {

    private final ApplicationRepository applicationRepository;
    private final TaskRepository taskRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;

    // ================= APPLY FOR TASK =================
    @Transactional
    public Application applyForTask(Long taskId, Long workerId, ApplyTaskRequest request) {

        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found"));

        if (task.getStatus() != TaskStatus.POSTED)
            throw new BadRequestException("Task not open for applications");

        User worker = userRepository.findById(workerId)
                .orElseThrow(() -> new ResourceNotFoundException("Worker not found"));

        if (task.getPostedBy().getId().equals(workerId))
            throw new BadRequestException("You cannot apply for your own task");

        if (request.getBidAmount() == null)
            throw new BadRequestException("Bid amount is required");

        if (task.getMaxBudget() != null && request.getBidAmount().compareTo(task.getMaxBudget()) > 0)
            throw new BadRequestException("Bid amount cannot exceed task budget ₹" + task.getMaxBudget());

        applicationRepository.findByTaskIdAndWorkerId(taskId, workerId)
                .ifPresent(app -> { throw new BadRequestException("You already applied for this task"); });

        Application application = new Application();
        application.setTask(task);
        application.setWorker(worker);
        application.setBidAmount(request.getBidAmount());
        application.setMessage(request.getMessage());
        application.setStatus(ApplicationStatus.APPLIED);
        application.setAppliedAt(LocalDateTime.now());

        Application saved = applicationRepository.save(application);

        // Notify poster about new application
        notificationService.notifyApplied(task.getPostedBy(), worker, task.getId(), task.getTitle());

        // ── INSTANT TASK: first applicant auto-assigned ──
        if (Boolean.TRUE.equals(task.getInstantTask())) {
            task.setAssignedTo(worker);
            task.setStatus(TaskStatus.ASSIGNED);
            saved.setStatus(ApplicationStatus.ACCEPTED);
            applicationRepository.save(saved);
            taskRepository.save(task);
            notificationService.notifyAssigned(worker, task.getId(), task.getTitle(), task.getEndTime());
        }

        return saved;
    }

    public boolean hasApplied(Long taskId, Long workerId) {
        return applicationRepository.findByTaskIdAndWorkerId(taskId, workerId).isPresent();
    }

    // ================= GET APPLICATIONS BY TASK =================
    public List<ApplicationListResponse> getApplicationsByTask(Long taskId, Long loggedInUserId) {

        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found"));

        if (!task.getPostedBy().getId().equals(loggedInUserId))
            throw new UnauthorizedException("Only task owner can view applicants");

        return applicationRepository.findByTaskId(taskId)
                .stream()
                .filter(app -> app.getStatus() != ApplicationStatus.WITHDRAWN)
                .map(app -> {
                    ApplicationListResponse dto = new ApplicationListResponse();
                    dto.setApplicationId(app.getId());
                    dto.setWorkerId(app.getWorker().getId());
                    dto.setWorkerName(app.getWorker().getName());
                    dto.setBidAmount(app.getBidAmount());
                    dto.setMessage(app.getMessage());
                    dto.setStatus(app.getStatus().name());
                    return dto;
                })
                .collect(Collectors.toList());
    }

    // ================= ACCEPT APPLICATION =================
    @Transactional
    public void acceptApplication(Long taskId, Long applicationId, Long loggedInUserId) {

        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found"));

        if (!task.getPostedBy().getId().equals(loggedInUserId))
            throw new BadRequestException("Only task owner can accept applications");

        Application selectedApp = applicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found"));

        if (!selectedApp.getTask().getId().equals(taskId))
            throw new BadRequestException("Application does not belong to this task");

        boolean alreadyAccepted = applicationRepository.findByTaskId(taskId)
                .stream().anyMatch(app -> app.getStatus() == ApplicationStatus.ACCEPTED);

        if (alreadyAccepted)
            throw new BadRequestException("An application is already accepted");

        task.setAssignedTo(selectedApp.getWorker());
        task.setStatus(TaskStatus.ASSIGNED);

        List<Application> apps = applicationRepository.findByTaskId(taskId);
        for (Application app : apps) {
            if (app.getId().equals(applicationId)) {
                app.setStatus(ApplicationStatus.ACCEPTED);
            } else if (app.getStatus() == ApplicationStatus.APPLIED) {
                app.setStatus(ApplicationStatus.REJECTED);
                notificationService.notifyRejected(app.getWorker(), task.getId(), task.getTitle());
            }
        }

        applicationRepository.saveAll(apps);
        taskRepository.save(task);

        // Notify assigned worker (in-app + email)
        notificationService.notifyAssigned(selectedApp.getWorker(), task.getId(), task.getTitle(), task.getEndTime());
        notificationService.sendAssignedEmail(selectedApp.getWorker(), task.getTitle(), task.getEndTime());
    }

    // ================= REJECT APPLICATION (by poster) =================
    @Transactional
    public void rejectApplication(Long applicationId, Long loggedInUserId) {

        Application app = applicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found"));

        Task task = app.getTask();

        if (!task.getPostedBy().getId().equals(loggedInUserId))
            throw new UnauthorizedException("Only task owner can reject applications");

        app.setStatus(ApplicationStatus.REJECTED);
        applicationRepository.save(app);
        notificationService.notifyRejected(app.getWorker(), task.getId(), task.getTitle());
    }

    // ================= WITHDRAW APPLICATION (by worker, before accepted) =================
    @Transactional
    public void withdrawApplication(Long taskId, Long workerId) {

        Application app = applicationRepository.findByTaskIdAndWorkerId(taskId, workerId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found"));

        if (app.getStatus() != ApplicationStatus.APPLIED)
            throw new BadRequestException("You can only withdraw a pending application");

        app.setStatus(ApplicationStatus.WITHDRAWN);
        applicationRepository.save(app);

        notificationService.notifyWithdrawn(app.getTask().getPostedBy(), app.getWorker(), taskId, app.getTask().getTitle());
    }

    // ================= WORKER RE-APPLY (after withdrawal, max 2 times) =================
    @Transactional
    public void reapplyForTask(Long taskId, Long workerId, ApplyTaskRequest request) {

        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found"));

        if (task.getStatus() != TaskStatus.POSTED)
            throw new BadRequestException("Task is no longer open for applications");

        Application app = applicationRepository.findByTaskIdAndWorkerId(taskId, workerId)
                .orElseThrow(() -> new ResourceNotFoundException("No previous application found"));

        if (app.getStatus() != ApplicationStatus.WITHDRAWN)
            throw new BadRequestException("You can only re-apply after withdrawing");

        if (app.getReapplyCount() >= 2)
            throw new BadRequestException("Maximum re-apply limit reached (2 times)");

        if (request.getBidAmount() == null)
            throw new BadRequestException("Bid amount is required");

        if (task.getMaxBudget() != null && request.getBidAmount().compareTo(task.getMaxBudget()) > 0)
            throw new BadRequestException("Bid amount cannot exceed task budget ₹" + task.getMaxBudget());

        app.setStatus(ApplicationStatus.APPLIED);
        app.setBidAmount(request.getBidAmount());
        app.setMessage(request.getMessage());
        app.setAppliedAt(LocalDateTime.now());
        app.setReapplyCount(app.getReapplyCount() + 1);
        applicationRepository.save(app);

        // Notify poster again
        User worker = app.getWorker();
        notificationService.notifyApplied(task.getPostedBy(), worker, task.getId(), task.getTitle());
    }

    // ================= WORKER REJECTS after ACCEPTED (backs out) =================
    @Transactional
    public void workerBackOut(Long taskId, Long workerId) {

        Application app = applicationRepository.findByTaskIdAndWorkerId(taskId, workerId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found"));

        if (app.getStatus() != ApplicationStatus.ACCEPTED)
            throw new BadRequestException("You can only back out from an accepted application");

        Task task = app.getTask();
        if (!task.getAssignedTo().getId().equals(workerId))
            throw new UnauthorizedException("Only assigned worker can back out");

        task.setAssignedTo(null);
        task.setStatus(TaskStatus.POSTED);
        taskRepository.save(task);

        app.setStatus(ApplicationStatus.WITHDRAWN);
        applicationRepository.save(app);

        notificationService.notifyWorkerBackedOut(task.getPostedBy(), app.getWorker(), task.getId(), task.getTitle());
    }
}