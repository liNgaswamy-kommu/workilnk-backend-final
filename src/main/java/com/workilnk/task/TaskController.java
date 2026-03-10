package com.workilnk.task;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.web.bind.annotation.*;

import com.workilnk.task.dto.CreateTaskRequest;
import com.workilnk.task.dto.TaskListResponse;
import com.workilnk.task.dto.TaskResponse;
import com.workilnk.task.dto.WorkerTaskResponse;
import com.workilnk.util.SecurityUtil;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/tasks")
@RequiredArgsConstructor
public class TaskController {

	private final TaskService taskService;

	@PostMapping
	public TaskResponse createTask(@RequestBody CreateTaskRequest request) {
		Long userId = SecurityUtil.getLoggedInUserId();
		return taskService.createTask(userId, request);
	}

	@GetMapping("/worker/my")
	public List<WorkerTaskResponse> getMyWorkerTasks() {
		Long workerId = SecurityUtil.getLoggedInUserId();
		return taskService.getTasksForWorker(workerId);
	}

	@GetMapping("/me")
	public List<TaskListResponse> getMyTasksByStatus(@RequestParam TaskStatus status) {
		Long userId = SecurityUtil.getLoggedInUserId();
		return taskService.getTasksByUserAndStatus(userId, status);
	}

	@PutMapping("/{taskId}")
	public TaskResponse updateTask(@PathVariable Long taskId, @RequestBody CreateTaskRequest request) {
		Long userId = SecurityUtil.getLoggedInUserId();
		return taskService.updateTask(taskId, userId, request);
	}

	@DeleteMapping("/{taskId}")
	public String deleteTask(@PathVariable Long taskId) {
		Long userId = SecurityUtil.getLoggedInUserId();
		taskService.deleteTask(taskId, userId);
		return "Task deleted successfully";
	}

	@GetMapping("/me/tasks")
	public List<TaskListResponse> getTasksByUser() {
		Long userId = SecurityUtil.getLoggedInUserId();
		return taskService.getTasksByUser(userId);
	}

	@PostMapping("/{taskId}/start")
	public String startTask(@PathVariable Long taskId) {
		Long workerId = SecurityUtil.getLoggedInUserId();
		taskService.startTask(taskId, workerId);
		return "Task started successfully";
	}

	@PostMapping("/{taskId}/complete")
	public String completeTask(@PathVariable Long taskId) {
		Long workerId = SecurityUtil.getLoggedInUserId();
		taskService.completeTask(taskId, workerId);
		return "Task completed successfully";
	}

	@PostMapping("/{taskId}/confirm")
	public String confirmTask(@PathVariable Long taskId) {
		Long userId = SecurityUtil.getLoggedInUserId();
		taskService.confirmTask(taskId, userId);
		return "Task confirmed and payment released";
	}

	@GetMapping("/{taskId}")
	public TaskResponse getTaskById(@PathVariable Long taskId) {
	    return taskService.getTaskById(taskId);
	}

	// ✅ OPEN TASKS with search/filter params + optional km radius
	@GetMapping("/open")
	public List<TaskResponse> getOpenTasks(
			@RequestParam(required = false) TaskCategory category,
			@RequestParam(required = false) String location,
			@RequestParam(required = false) BigDecimal minBudget,
			@RequestParam(required = false) BigDecimal maxBudget,
			@RequestParam(required = false) String search,
			@RequestParam(required = false) Double workerLat,
			@RequestParam(required = false) Double workerLng,
			@RequestParam(required = false) Double radiusKm) {
		Long userId = SecurityUtil.getLoggedInUserId();
		return taskService.getOpenTasks(userId, category, location, minBudget, maxBudget, search, workerLat, workerLng, radiusKm);
	}
	
	@PostMapping("/{taskId}/cancel")
	public String cancelTask(@PathVariable Long taskId) {
	    Long userId = SecurityUtil.getLoggedInUserId();
	    taskService.cancelTask(taskId, userId);
	    return "Task cancelled";
	}

	@PostMapping("/{taskId}/repost")
	public TaskResponse repostTask(@PathVariable Long taskId) {
	    Long userId = SecurityUtil.getLoggedInUserId();
	    return taskService.repostTask(taskId, userId);
	}
}