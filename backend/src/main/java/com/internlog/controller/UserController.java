package com.internlog.controller;

import com.internlog.common.ApiResponse;
import com.internlog.domain.User;
import com.internlog.dto.Dtos;
import com.internlog.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
public class UserController {
    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/profile")
    public ResponseEntity<?> getProfile(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(ApiResponse.ok(userService.getProfile(user)));
    }

    @GetMapping("/{userId}")
    public ResponseEntity<?> getProfileById(@AuthenticationPrincipal User user,
                                            @PathVariable String userId) {
        return ResponseEntity.ok(ApiResponse.ok(userService.getProfileById(user, userId)));
    }

    @PutMapping("/profile")
    public ResponseEntity<?> updateProfile(@AuthenticationPrincipal User user,
                                           @Valid @RequestBody Dtos.UserProfileUpdateRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Your student profile has been updated successfully.",
                userService.updateProfile(user, request)));
    }

    @PutMapping("/{userId}")
    public ResponseEntity<?> updateProfileById(@AuthenticationPrincipal User user,
                                               @PathVariable String userId,
                                               @Valid @RequestBody Dtos.UserProfileUpdateRequest request) {
        userService.getProfileById(user, userId);
        return ResponseEntity.ok(ApiResponse.ok("Your student profile has been updated successfully.",
                userService.updateProfile(user, request)));
    }
}
