package com.internlog.controller;

import com.internlog.common.ApiResponse;
import com.internlog.common.PageParams;
import com.internlog.domain.User;
import com.internlog.dto.Dtos;
import com.internlog.service.LogService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/logs")
public class LogController {
    private final LogService logService;

    public LogController(LogService logService) {
        this.logService = logService;
    }

    @GetMapping
    public ResponseEntity<?> list(@AuthenticationPrincipal User user,
                                  @RequestParam(required = false) String from,
                                  @RequestParam(required = false) String to,
                                  @RequestParam(defaultValue = "1") int page,
                                  @RequestParam(defaultValue = "50") int limit) {
        return ResponseEntity.ok(ApiResponse.ok(logService.list(user, from, to,
                PageParams.page(page), PageParams.limit(limit, 200))));
    }

    @GetMapping("/today")
    public ResponseEntity<?> today(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(ApiResponse.ok(logService.today(user)));
    }

    @GetMapping("/summary")
    public ResponseEntity<?> summary(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(ApiResponse.ok(logService.summary(user)));
    }

    @PostMapping("/time-in")
    public ResponseEntity<?> timeIn(@AuthenticationPrincipal User user,
                                    @Valid @RequestBody Dtos.TimeInRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Time In recorded successfully.", logService.timeIn(user, request)));
    }

    @PutMapping("/{logId}/time-out")
    public ResponseEntity<?> timeOut(@AuthenticationPrincipal User user,
                                     @PathVariable String logId,
                                     @Valid @RequestBody Dtos.TimeOutRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Time Out recorded successfully.",
                logService.timeOut(user, logId, request)));
    }

    @PutMapping("/{logId}")
    public ResponseEntity<?> update(@AuthenticationPrincipal User user,
                                    @PathVariable String logId,
                                    @Valid @RequestBody Dtos.UpdateLogRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Time log updated successfully.",
                logService.update(user, logId, request)));
    }

    @DeleteMapping("/{logId}")
    public ResponseEntity<?> delete(@AuthenticationPrincipal User user, @PathVariable String logId) {
        return ResponseEntity.ok(ApiResponse.ok("Time log deleted successfully.",
                logService.delete(user, logId)));
    }
}
