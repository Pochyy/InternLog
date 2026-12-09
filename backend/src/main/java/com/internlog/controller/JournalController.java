package com.internlog.controller;

import com.internlog.common.ApiResponse;
import com.internlog.common.PageParams;
import com.internlog.domain.User;
import com.internlog.dto.Dtos;
import com.internlog.service.JournalService;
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
@RequestMapping("/api/journals")
public class JournalController {
    private final JournalService journalService;

    public JournalController(JournalService journalService) {
        this.journalService = journalService;
    }

    @GetMapping
    public ResponseEntity<?> list(@AuthenticationPrincipal User user,
                                  @RequestParam(required = false) String q,
                                  @RequestParam(required = false) String from,
                                  @RequestParam(required = false) String to,
                                  @RequestParam(defaultValue = "1") int page,
                                  @RequestParam(defaultValue = "50") int limit) {
        return ResponseEntity.ok(ApiResponse.ok(journalService.list(user, q, from, to,
                PageParams.page(page), PageParams.limit(limit, 200))));
    }

    @PostMapping("/ai-polish")
    public ResponseEntity<?> aiPolish(@AuthenticationPrincipal User user,
                                      @Valid @RequestBody Dtos.AiPolishRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(
                "AI draft generated. Review and edit it before saving.",
                journalService.aiPolish(user, request)));
    }

    @PostMapping
    public ResponseEntity<?> create(@AuthenticationPrincipal User user,
                                    @Valid @RequestBody Dtos.JournalRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Journal entry created successfully.",
                        journalService.create(user, request)));
    }

    @GetMapping("/{journalId}")
    public ResponseEntity<?> get(@AuthenticationPrincipal User user,
                                 @PathVariable String journalId) {
        return ResponseEntity.ok(ApiResponse.ok(journalService.get(user, journalId)));
    }

    @PutMapping("/{journalId}")
    public ResponseEntity<?> update(@AuthenticationPrincipal User user,
                                    @PathVariable String journalId,
                                    @Valid @RequestBody Dtos.JournalRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Journal entry updated successfully.",
                journalService.update(user, journalId, request)));
    }

    @DeleteMapping("/{journalId}")
    public ResponseEntity<?> delete(@AuthenticationPrincipal User user,
                                    @PathVariable String journalId) {
        journalService.delete(user, journalId);
        return ResponseEntity.ok(ApiResponse.message("Journal entry deleted successfully."));
    }
}
