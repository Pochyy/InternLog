package com.internlog.controller;

import com.internlog.common.ApiResponse;
import com.internlog.domain.User;
import com.internlog.dto.Dtos;
import com.internlog.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public ResponseEntity<?> register(@Valid @RequestBody Dtos.RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Account created successfully.", authService.register(request)));
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody Dtos.LoginRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Login successful.", authService.login(request)));
    }

    @PostMapping("/logout")
    public ResponseEntity<?> logout(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        authService.logout(token(authorization));
        return ResponseEntity.ok(ApiResponse.message("Logged out successfully. Session terminated."));
    }

    @GetMapping("/me")
    public ResponseEntity<?> me(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(ApiResponse.ok(authService.me(user)));
    }

    @PutMapping("/change-password")
    public ResponseEntity<?> changePassword(
            @AuthenticationPrincipal User user,
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @Valid @RequestBody Dtos.ChangePasswordRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Your password has been changed successfully.",
                authService.changePassword(user, token(authorization), request)));
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<?> forgotPassword(@Valid @RequestBody Dtos.ForgotPasswordRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Password recovery token generated. Use the recovery link below within 15 minutes.",
                authService.forgotPassword(request)));
    }

    @GetMapping("/verify-reset-token")
    public ResponseEntity<?> verifyResetToken(@RequestParam("token") String token) {
        return ResponseEntity.ok(ApiResponse.ok(authService.verifyResetToken(token)));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<?> resetPassword(@Valid @RequestBody Dtos.ResetPasswordRequest request) {
        authService.resetPassword(request);
        return ResponseEntity.ok(ApiResponse.message(
                "Your password has been reset successfully. You can now sign in with your new password."));
    }

    @GetMapping("/google/url")
    public ResponseEntity<?> googleUrl() {
        return ResponseEntity.ok(ApiResponse.ok(authService.googleUrl()));
    }

    @PostMapping("/google")
    public ResponseEntity<?> google(@RequestBody Dtos.GoogleAuthRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Google sign-in successful.", authService.googleAuth(request)));
    }

    private String token(String authorization) {
        return authorization != null && authorization.startsWith("Bearer ")
                ? authorization.substring(7) : null;
    }
}
