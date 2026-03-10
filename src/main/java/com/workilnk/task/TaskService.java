package com.workilnk.task;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.workilnk.application.Application;
import com.workilnk.application.ApplicationRepository;
import com.workilnk.exception.BadRequestException;
import com.workilnk.exception.ResourceNotFoundException;
import com.workilnk.exception.UnauthorizedException;
import com.workilnk.notification.NotificationService;
import com.workilnk.task.dto.CreateTaskRequest;
import com.workilnk.task.dto.TaskListResponse;
import com.workilnk.task.dto.TaskResponse;
import com.workilnk.task.dto.WorkerTaskResponse;
import com.workilnk.task.handler.TaskCategoryHandler;
import com.workilnk.user.User;
import com.workilnk.user.UserRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class TaskService {

    private final TaskRepository taskRepository;
    private final UserRepository userRepository;
    private final ApplicationRepository applicationRepository;
    private final Map<TaskCategory, TaskCategoryHandler> handlerMap;
    private final NotificationService notificationService;

    /* ── CREATE ── */
    public TaskResponse createTask(Long userId, CreateTaskRequest request) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (request.getTitle() == null || request.getTitle().isBlank())
            throw new BadRequestException("Title is required");
        if (request.getToLocation() == null || request.getToLocation().isBlank())
            throw new BadRequestException("Work location is required");
        if (request.getMaxBudget() == null)
            throw new BadRequestException("Max budget is required");
        if (request.getMaxBudget().doubleValue() < 1)
            throw new BadRequestException("Budget must be at least ₹1");
        if (request.getMinBudget() != null && request.getMinBudget().compareTo(request.getMaxBudget()) > 0)
            throw new BadRequestException("Min budget cannot exceed max budget");
        if (request.getStartDate() == null || request.getEndDate() == null)
            throw new BadRequestException("Start and end date are required");
        if (request.getEndDate().isBefore(request.getStartDate()))
            throw new BadRequestException("End date must be after start date");

        Task task = new Task();
        task.setTitle(request.getTitle().trim());
        task.setDescription(request.getDescription());
        task.setPriority(request.getPriority() != null ? request.getPriority() : TaskPriority.MEDIUM);
        task.setFromLocation(request.getFromLocation());
        task.setToLocation(request.getToLocation());
        task.setToLat(request.getToLat());
        task.setToLng(request.getToLng());
        task.setMinBudget(request.getMinBudget());
        task.setMaxBudget(request.getMaxBudget());
        task.setStartDate(request.getStartDate());
        task.setEndDate(request.getEndDate());
        task.setStartTime(request.getStartTime());
        task.setEndTime(request.getEndTime());
        task.setInstantTask(request.getInstantTask() != null && request.getInstantTask());
        task.setPostedBy(user);
        task.setStatus(TaskStatus.POSTED);
        task.setCreatedAt(LocalDateTime.now());

        if (request.getCategory() != null) {
            task.setCategory(request.getCategory());
            TaskCategoryHandler handler = handlerMap.get(request.getCategory());
            if (handler != null) { handler.validate(request); handler.populateDetails(task, request); }
        }

        TaskDetails details = new TaskDetails();
        details.setTask(task);
        task.setTaskDetails(details);

        if (isSameDay(task.getStartDate(), task.getEndDate())) {
            if (request.getDetails() != null && request.getDetails().getCompletionTime() != null)
                details.setCompletionTime(request.getDetails().getCompletionTime());
        } else {
            long days = task.getStartDate().until(task.getEndDate()).getDays() + 1;
            details.setNumberOfDays((int) days);
        }

        Task saved = taskRepository.save(task);
        notificationService.notifyTaskPosted(user, saved.getId(), saved.getTitle());
        return mapToResponse(saved);
    }

    /* ── GET SINGLE TASK ── */
    public TaskResponse getTaskById(Long taskId) {
        Task task = taskRepository.findById(taskId)
            .orElseThrow(() -> new ResourceNotFoundException("Task not found"));
        return mapToResponse(task);
    }

    /* ── WORKER TASKS ── */
    public List<WorkerTaskResponse> getTasksForWorker(Long workerId) {
        userRepository.findById(workerId).orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return applicationRepository.findByWorkerId(workerId).stream()
            .map(app -> {
                Task task = app.getTask();
                WorkerTaskResponse dto = new WorkerTaskResponse();
                dto.setTaskId(task.getId());
                dto.setTitle(task.getTitle());
                dto.setCategory(task.getCategory() != null ? task.getCategory().name() : null);
                dto.setFromLocation(task.getFromLocation());
                dto.setToLocation(task.getToLocation());
                dto.setMinBudget(task.getMinBudget());
                dto.setMaxBudget(task.getMaxBudget());
                dto.setStartDate(task.getStartDate());
                dto.setEndDate(task.getEndDate());
                dto.setStartTime(task.getStartTime());
                dto.setEndTime(task.getEndTime());
                dto.setPriority(task.getPriority());
                if (task.getTaskDetails() != null) {
                    dto.setCompletionTime(task.getTaskDetails().getCompletionTime());
                    dto.setNumberOfDays(task.getTaskDetails().getNumberOfDays());
                }
                dto.setInstantTask(task.getInstantTask());
                dto.setTaskStatus(task.getStatus());
                dto.setApplicationStatus(app.getStatus());
                dto.setBidAmount(app.getBidAmount());
                dto.setMessage(app.getMessage());
                dto.setApplicationId(app.getId());
                dto.setReapplyCount(app.getReapplyCount());
                dto.setPostedByName(task.getPostedBy().getName());
                return dto;
            }).toList();
    }

    /* ── POSTER TASKS BY STATUS ── */
    public List<TaskListResponse> getTasksByUserAndStatus(Long userId, TaskStatus status) {
        return taskRepository.findByPostedByIdAndStatusOrderByPriority(userId, status)
            .stream().map(this::mapToListResponse).toList();
    }

    public List<TaskListResponse> getTasksByUser(Long userId) {
        return taskRepository.findByPostedById(userId)
            .stream().map(this::mapToListResponse).collect(Collectors.toList());
    }

    /* ── UPDATE ── */
    public TaskResponse updateTask(Long taskId, Long userId, CreateTaskRequest request) {
        Task task = taskRepository.findById(taskId)
            .orElseThrow(() -> new ResourceNotFoundException("Task not found"));
        if (!task.getPostedBy().getId().equals(userId))
            throw new UnauthorizedException("You can edit only your task");
        if (task.getStatus() != TaskStatus.POSTED)
            throw new BadRequestException("Only POSTED tasks can be edited");

        task.setTitle(request.getTitle());
        task.setDescription(request.getDescription());
        task.setCategory(request.getCategory());
        task.setPriority(request.getPriority() != null ? request.getPriority() : task.getPriority());
        task.setFromLocation(request.getFromLocation());
        task.setToLocation(request.getToLocation());
        task.setToLat(request.getToLat());
        task.setToLng(request.getToLng());
        task.setMinBudget(request.getMinBudget());
        task.setMaxBudget(request.getMaxBudget());
        task.setStartDate(request.getStartDate());
        task.setEndDate(request.getEndDate());
        task.setStartTime(request.getStartTime());
        task.setEndTime(request.getEndTime());
        task.setInstantTask(request.getInstantTask() != null && request.getInstantTask());
        return mapToResponse(taskRepository.save(task));
    }

    /* ── REPOST (cancelled task) ── */
    public TaskResponse repostTask(Long taskId, Long userId) {
        Task task = taskRepository.findById(taskId)
            .orElseThrow(() -> new ResourceNotFoundException("Task not found"));
        if (!task.getPostedBy().getId().equals(userId))
            throw new UnauthorizedException("You can repost only your own task");
        if (task.getStatus() != TaskStatus.CANCELLED)
            throw new BadRequestException("Only cancelled tasks can be reposted");

        task.setStatus(TaskStatus.POSTED);
        task.setAssignedTo(null);
        task.setCreatedAt(LocalDateTime.now());
        Task saved = taskRepository.save(task);
        notificationService.notifyTaskPosted(task.getPostedBy(), saved.getId(), saved.getTitle());
        return mapToResponse(saved);
    }

    /* ── CANCEL ── */
    public void cancelTask(Long taskId, Long userId) {
        Task task = taskRepository.findById(taskId)
            .orElseThrow(() -> new ResourceNotFoundException("Task not found"));
        if (!task.getPostedBy().getId().equals(userId))
            throw new UnauthorizedException("You can cancel only your task");
        if (task.getStatus() == TaskStatus.COMPLETED || task.getStatus() == TaskStatus.PAID)
            throw new BadRequestException("Completed or paid tasks cannot be cancelled");
        task.setStatus(TaskStatus.CANCELLED);
        taskRepository.save(task);
    }

    /* ── DELETE ── */
    public void deleteTask(Long taskId, Long userId) {
        Task task = taskRepository.findById(taskId)
            .orElseThrow(() -> new ResourceNotFoundException("Task not found"));
        if (!task.getPostedBy().getId().equals(userId))
            throw new UnauthorizedException("You can delete only your task");
        if (task.getStatus() != TaskStatus.POSTED)
            throw new BadRequestException("Only POSTED tasks can be deleted");

        // Delete applications first to avoid FK constraint
        List<Application> apps = applicationRepository.findByTaskId(taskId);
        if (!apps.isEmpty()) applicationRepository.deleteAll(apps);

        taskRepository.delete(task);
    }

    /* ── OPEN TASKS (with server-side search/sort by priority + optional km radius) ── */
    public List<TaskResponse> getOpenTasks(Long userId, TaskCategory category, String location,
                                            BigDecimal minBudget, BigDecimal maxBudget, String search,
                                            Double workerLat, Double workerLng, Double radiusKm) {
        List<Long> appliedTaskIds = applicationRepository.findTaskIdsByWorkerId(userId);

        return taskRepository.searchOpenTasks(userId, category, location, minBudget, maxBudget, search)
            .stream()
            .filter(t -> !appliedTaskIds.contains(t.getId()))
            .filter(t -> {
                // Apply km radius filter if worker coords provided
                if (workerLat != null && workerLng != null && radiusKm != null && radiusKm > 0) {
                    if (t.getToLat() == null || t.getToLng() == null) return true; // no coords = show
                    double dist = haversine(workerLat, workerLng, t.getToLat(), t.getToLng());
                    return dist <= radiusKm;
                }
                return true;
            })
            .map(t -> {
                TaskResponse r = TaskResponse.fromEntity(t);
                r.setApplicantCount(applicationRepository.countActiveByTaskId(t.getId()));
                return r;
            })
            .toList();
    }

    /* ── STATUS ACTIONS ── */
    public void startTask(Long taskId, Long workerId) {
        Task task = taskRepository.findById(taskId)
            .orElseThrow(() -> new ResourceNotFoundException("Task not found"));
        if (task.getStatus() != TaskStatus.ASSIGNED)
            throw new BadRequestException("Task is not in ASSIGNED status");
        if (!task.getAssignedTo().getId().equals(workerId))
            throw new UnauthorizedException("Only assigned worker can start this task");
        if (task.getStartDate() != null && task.getStartDate().isAfter(LocalDate.now()))
            throw new BadRequestException("You can only start the task on or after the start date");
        task.setStatus(TaskStatus.IN_PROGRESS);
        taskRepository.save(task);
    }

    public void completeTask(Long taskId, Long workerId) {
        Task task = taskRepository.findById(taskId)
            .orElseThrow(() -> new ResourceNotFoundException("Task not found"));
        if (task.getStatus() != TaskStatus.IN_PROGRESS)
            throw new BadRequestException("Task is not in progress");
        if (!task.getAssignedTo().getId().equals(workerId))
            throw new UnauthorizedException("Only assigned worker can complete this task");
        task.setStatus(TaskStatus.COMPLETED);
        taskRepository.save(task);
        notificationService.notifyTaskCompleted(task.getPostedBy(), task.getId(), task.getTitle());
    }

    public void confirmTask(Long taskId, Long userId) {
        Task task = taskRepository.findById(taskId)
            .orElseThrow(() -> new ResourceNotFoundException("Task not found"));
        if (task.getStatus() != TaskStatus.COMPLETED)
            throw new BadRequestException("Task is not completed yet");
        if (!task.getPostedBy().getId().equals(userId))
            throw new UnauthorizedException("Only task owner can confirm");
        task.setStatus(TaskStatus.PAID);
        taskRepository.save(task);
        notificationService.notifyPaymentReleased(task.getAssignedTo(), task.getId(), task.getTitle());
    }

    /* ── HAVERSINE distance (km) ── */
    public static double haversine(double lat1, double lng1, double lat2, double lng2) {
        final double R = 6371.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat/2) * Math.sin(dLat/2)
                 + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                 * Math.sin(dLng/2) * Math.sin(dLng/2);
        return R * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1-a));
    }

    /* ── MAPPERS ── */
    private TaskResponse mapToResponse(Task task) {
        TaskResponse r = new TaskResponse();
        r.setId(task.getId());
        r.setTitle(task.getTitle());
        r.setCategory(task.getCategory() != null ? task.getCategory().name() : null);
        r.setPriority(task.getPriority());
        r.setFromLocation(task.getFromLocation());
        r.setToLocation(task.getToLocation());
        r.setMinBudget(task.getMinBudget());
        r.setMaxBudget(task.getMaxBudget());
        r.setStartDate(task.getStartDate());
        r.setEndDate(task.getEndDate());
        r.setStartTime(task.getStartTime());
        r.setEndTime(task.getEndTime());
        r.setInstantTask(task.getInstantTask());
        r.setStatus(task.getStatus().name());
        r.setPostedByUserId(task.getPostedBy().getId());
        r.setPostedByName(task.getPostedBy().getName());
        return r;
    }

    private TaskListResponse mapToListResponse(Task task) {
        TaskListResponse r = new TaskListResponse();
        r.setId(task.getId());
        r.setTitle(task.getTitle());
        r.setDescription(task.getDescription());
        r.setCategory(task.getCategory());
        r.setPriority(task.getPriority());
        r.setFromLocation(task.getFromLocation());
        r.setToLocation(task.getToLocation());
        r.setMinBudget(task.getMinBudget());
        r.setMaxBudget(task.getMaxBudget());
        r.setStartDate(task.getStartDate());
        r.setEndDate(task.getEndDate());
        r.setStartTime(task.getStartTime());
        r.setEndTime(task.getEndTime());
        r.setInstantTask(task.getInstantTask());
        if (task.getTaskDetails() != null)
            r.setNumberOfDays(task.getTaskDetails().getNumberOfDays());
        r.setApplicantCount(applicationRepository.countActiveByTaskId(task.getId()));
        r.setStatus(task.getStatus());
        return r;
    }

    private boolean isSameDay(LocalDate start, LocalDate end) {
        return start != null && end != null && start.isEqual(end);
    }
}