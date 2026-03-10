package com.workilnk.application;

import java.util.List;

import org.springframework.web.bind.annotation.*;

import com.workilnk.application.dto.ApplicationListResponse;
import com.workilnk.application.dto.ApplyTaskRequest;
import com.workilnk.util.SecurityUtil;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/applications")
@RequiredArgsConstructor
public class ApplicationController {

    private final ApplicationService applicationService;

    @PostMapping("/tasks/{taskId}/apply")
    public String applyForTask(@PathVariable Long taskId, @RequestBody ApplyTaskRequest request) {
        Long workerId = SecurityUtil.getLoggedInUserId();
        applicationService.applyForTask(taskId, workerId, request);
        return "Applied successfully";
    }
    
    @GetMapping("/tasks/{taskId}/applied")
    public boolean hasApplied(@PathVariable Long taskId) {
        Long userId = SecurityUtil.getLoggedInUserId();
        return applicationService.hasApplied(taskId, userId);
    }

    @GetMapping("/task/{taskId}")
    public List<ApplicationListResponse> getApplicationsByTask(@PathVariable Long taskId) {
        Long userId = SecurityUtil.getLoggedInUserId();
        return applicationService.getApplicationsByTask(taskId, userId);
    }

    @PostMapping("/tasks/{taskId}/applications/{applicationId}/accept")
    public String acceptApplication(@PathVariable Long taskId, @PathVariable Long applicationId) {
        Long userId = SecurityUtil.getLoggedInUserId();
        applicationService.acceptApplication(taskId, applicationId, userId);
        return "Application accepted and worker assigned";
    }

    @PostMapping("/{applicationId}/reject")
    public String rejectApplication(@PathVariable Long applicationId) {
        Long userId = SecurityUtil.getLoggedInUserId();
        applicationService.rejectApplication(applicationId, userId);
        return "Application rejected";
    }

    // Worker withdraws BEFORE poster accepts
    @PostMapping("/tasks/{taskId}/withdraw")
    public String withdrawApplication(@PathVariable Long taskId) {
        Long workerId = SecurityUtil.getLoggedInUserId();
        applicationService.withdrawApplication(taskId, workerId);
        return "Application withdrawn";
    }

    // Worker re-applies after withdrawal (max 2 times, task must still be POSTED)
    @PostMapping("/tasks/{taskId}/reapply")
    public String reapplyForTask(@PathVariable Long taskId, @RequestBody ApplyTaskRequest request) {
        Long workerId = SecurityUtil.getLoggedInUserId();
        applicationService.reapplyForTask(taskId, workerId, request);
        return "Re-applied successfully";
    }

    // Worker backs out AFTER poster accepted (task goes back to POSTED)
    @PostMapping("/tasks/{taskId}/backout")
    public String workerBackOut(@PathVariable Long taskId) {
        Long workerId = SecurityUtil.getLoggedInUserId();
        applicationService.workerBackOut(taskId, workerId);
        return "Backed out. Task is now open again.";
    }
}