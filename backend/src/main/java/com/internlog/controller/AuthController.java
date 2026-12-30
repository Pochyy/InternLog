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
                "If eligible, check your email for a recovery code.",
                authService.forgotPassword(request)));
    }

    @PostMapping("/resend-verification")
    public ResponseEntity<?> resend(@AuthenticationPrincipal User user) {
        authService.resendVerification(user);
        return ResponseEntity.ok(ApiResponse.message("Check your email. If needed, wait one minute before requesting another code."));
    }

    @PostMapping("/request-email-change")
    public ResponseEntity<?> requestEmail(@AuthenticationPrincipal User user,
            @RequestHeader("Authorization") String authorization, @Valid @RequestBody Dtos.EmailChangeRequest request) {
        authService.requestEmailChange(user, token(authorization), request.email());
        return ResponseEntity.ok(ApiResponse.message("Check the new email for a verification code."));
    }

    @PostMapping("/verify-email")
    public ResponseEntity<?> verifyEmail(@AuthenticationPrincipal User user,
            @RequestHeader("Authorization") String authorization, @Valid @RequestBody Dtos.VerifyEmailRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(authService.verifyEmail(user, token(authorization), request.code())));
    }

    @PostMapping("/enable-password")
    public ResponseEntity<?> enablePassword(@AuthenticationPrincipal User user,
            @RequestHeader("Authorization") String authorization, @Valid @RequestBody Dtos.EnablePasswordRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(authService.enablePassword(user, token(authorization), request.password())));
    }

    @GetMapping("/google/link/url")
    public ResponseEntity<?> googleLinkUrl(@AuthenticationPrincipal User user, @RequestHeader("Authorization") String authorization) {
        return ResponseEntity.ok(ApiResponse.ok(authService.linkGoogleUrl(user, token(authorization))));
    }

    @PostMapping("/google/link")
    public ResponseEntity<?> linkGoogle(@AuthenticationPrincipal User user, @RequestHeader("Authorization") String authorization,
            @RequestBody Dtos.GoogleAuthRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(authService.linkGoogle(user, token(authorization), request)));
    }

    @GetMapping("/verify-reset-token")
    public ResponseEntity<?> verifyResetToken(@RequestParam("token") String token) {
        return ResponseEntity.ok().header("Cache-Control", "no-store").body(ApiResponse.ok(authService.verifyResetToken(token)));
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
