package com.internlog.controller;

import com.internlog.common.ApiResponse;
import com.internlog.domain.User;
import com.internlog.dto.Dtos;
import com.internlog.service.ProfileService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/profile")
public class ProfileController {
    private final ProfileService profileService;

    public ProfileController(ProfileService profileService) {
        this.profileService = profileService;
    }

    @GetMapping
    public ResponseEntity<?> getProfile(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(ApiResponse.ok(profileService.getProfile(user.getUserId())));
    }

    @PutMapping
    public ResponseEntity<?> upsertProfile(@AuthenticationPrincipal User user,
                                           @Valid @RequestBody Dtos.ProfileUpsertRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("OJT Profile configuration saved successfully.",
                profileService.upsertProfile(user, request)));
    }
}
