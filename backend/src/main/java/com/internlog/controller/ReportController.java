package com.internlog.controller;

import com.internlog.common.ApiException;
import com.internlog.common.ApiResponse;
import com.internlog.common.PageParams;
import com.internlog.domain.User;
import com.internlog.dto.Dtos;
import com.internlog.service.ReportService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reports")
public class ReportController {
    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/weeks")
    public ResponseEntity<?> weeks(@AuthenticationPrincipal User user,
                                   @RequestParam(defaultValue = "1") int page,
                                   @RequestParam(defaultValue = "100") int limit) {
        return ResponseEntity.ok(ApiResponse.ok(reportService.listWeeks(user.getUserId(),
                PageParams.page(page), PageParams.limit(limit, 200))));
    }

    @GetMapping("/weekly")
    public ResponseEntity<?> weekly(@AuthenticationPrincipal User user,
                                    @RequestParam(value = "week_start", required = false) String weekStart) {
        if (weekStart == null || weekStart.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "week_start is required in YYYY-MM-DD format.");
        }
        return ResponseEntity.ok(ApiResponse.ok(reportService.detail(user.getUserId(), weekStart.trim())));
    }

    @PostMapping("/weekly/summarize")
    public ResponseEntity<?> summarize(@AuthenticationPrincipal User user,
                                       @Valid @RequestBody Dtos.SummarizeRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(
                "AI weekly summary draft generated. Review and edit it before saving.",
                reportService.summarize(user.getUserId(), request.weekStart())));
    }

    @PostMapping("/weekly")
    public ResponseEntity<?> save(@AuthenticationPrincipal User user,
                                  @Valid @RequestBody Dtos.SaveWeeklyRequest request) {
        ReportService.SaveResult result = reportService.save(user.getUserId(),
                request.weekStart(), request.summary(), request.sourceRevision());
        return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK)
                .body(ApiResponse.ok(result.created()
                                ? "Weekly report saved successfully."
                                : "Weekly report updated successfully.",
                        new Dtos.ReportResponse(result.report())));
    }

    @PutMapping("/weekly/{reportId}")
    public ResponseEntity<?> update(@AuthenticationPrincipal User user,
                                    @PathVariable String reportId,
                                    @Valid @RequestBody Dtos.UpdateWeeklyRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Weekly report updated successfully.",
                new Dtos.ReportResponse(reportService.update(user.getUserId(), reportId,
                        request.summary(), request.weekStart(), request.sourceRevision()))));
    }

    @GetMapping("/weekly/{reportId}/pdf")
    public ResponseEntity<byte[]> pdf(@AuthenticationPrincipal User user,
                                      @PathVariable String reportId) {
        ReportService.PdfResult result = reportService.pdf(user.getUserId(), reportId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"InternLog-Weekly-Report-" + result.weekStart() + ".pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .contentLength(result.bytes().length)
                .body(result.bytes());
    }
}
