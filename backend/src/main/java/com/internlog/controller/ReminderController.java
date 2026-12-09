package com.internlog.controller;

import com.internlog.common.ApiResponse;
import com.internlog.domain.User;
import com.internlog.service.ReminderService;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reminders")
public class ReminderController {
    private final ReminderService reminderService;

    public ReminderController(ReminderService reminderService) {
        this.reminderService = reminderService;
    }

    @PostMapping("/run")
    public ResponseEntity<?> run(@AuthenticationPrincipal User user) {
        Map<String, Object> result = reminderService.runReminders(user.getUserId(), null, true);
        String message = Boolean.TRUE.equals(result.get("enabled"))
                ? "Reminder check completed."
                : "Reminders are disabled by configuration.";
        return ResponseEntity.ok(ApiResponse.ok(message, result));
    }
}
