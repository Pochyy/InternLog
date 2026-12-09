package com.internlog.service;

import com.internlog.common.ApiException;
import com.internlog.common.DateTimeUtils;
import com.internlog.config.AppProperties;
import com.internlog.config.JwtService;
import com.internlog.domain.OjtProfile;
import com.internlog.domain.PasswordResetToken;
import com.internlog.domain.RevokedToken;
import com.internlog.domain.User;
import com.internlog.dto.Dtos;
import com.internlog.repo.OjtProfileRepository;
import com.internlog.repo.PasswordResetTokenRepository;
import com.internlog.repo.RevokedTokenRepository;
import com.internlog.repo.UserRepository;
import io.jsonwebtoken.Claims;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
    private final UserRepository users;
    private final OjtProfileRepository profiles;
    private final RevokedTokenRepository revokedTokens;
    private final PasswordResetTokenRepository resetTokens;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final MetricsService metricsService;
    private final GoogleAuthService googleAuthService;
    private final AppProperties properties;

    public AuthService(UserRepository users, OjtProfileRepository profiles,
                       RevokedTokenRepository revokedTokens, PasswordResetTokenRepository resetTokens,
                       PasswordEncoder passwordEncoder, JwtService jwtService,
                       MetricsService metricsService, GoogleAuthService googleAuthService,
                       AppProperties properties) {
        this.users = users;
        this.profiles = profiles;
        this.revokedTokens = revokedTokens;
        this.resetTokens = resetTokens;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.metricsService = metricsService;
        this.googleAuthService = googleAuthService;
        this.properties = properties;
    }

    public Dtos.AuthResponse register(Dtos.RegisterRequest request) {
        String email = request.email().trim().toLowerCase();
        if (request.confirmPassword() != null && !request.password().equals(request.confirmPassword())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Password and Confirm Password do not match.");
        }
        if (users.findByEmailIgnoreCase(email).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "An account with this email address already exists.");
        }

        String now = DateTimeUtils.nowIso();
        String fullName = request.fullName().trim();
        User user = new User();
        user.setUserId(UUID.randomUUID().toString());
        user.setEmail(email);
        user.setFullName(fullName);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole("student");
        user.setProfilePictureUrl(avatar(fullName));
        user.setCreatedAt(now);
        user.setUpdatedAt(now);
        user.setLastLoginAt(now);
        user.setTokenVersion(0);
        users.save(user);

        return new Dtos.AuthResponse(jwtService.generate(user), toUserDto(user), null);
    }

    public Dtos.AuthResponse login(Dtos.LoginRequest request) {
        String email = request.email().trim().toLowerCase();
        User user = users.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED,
                        "Invalid email or password. Please check your credentials and try again."));
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED,
                    "Invalid email or password. Please check your credentials and try again.");
        }

        String now = DateTimeUtils.nowIso();
        user.setLastLoginAt(now);
        users.save(user);
        return new Dtos.AuthResponse(jwtService.generate(user), toUserDto(user),
                attachMetrics(profiles.findByUserUserId(user.getUserId()).orElse(null), user.getUserId()));
    }

    public void logout(String token) {
        if (token == null || token.isBlank() || revokedTokens.existsByToken(token)) return;
        long expiresAt;
        try {
            expiresAt = jwtService.expiresAtEpoch(token);
        } catch (Exception error) {
            expiresAt = Instant.now().plus(24, ChronoUnit.HOURS).toEpochMilli();
        }
        RevokedToken revoked = new RevokedToken();
        revoked.setToken(token);
        revoked.setRevokedAt(DateTimeUtils.nowIso());
        revoked.setExpiresAt(Instant.ofEpochMilli(expiresAt).toString());
        revokedTokens.save(revoked);
    }

    public Dtos.MeResponse me(User user) {
        return new Dtos.MeResponse(toUserDto(user),
                attachMetrics(profiles.findByUserUserId(user.getUserId()).orElse(null), user.getUserId()));
    }

    @Transactional
    public Dtos.TokenData changePassword(User user, String token, Dtos.ChangePasswordRequest request) {
        User record = users.findById(user.getUserId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User account not found."));
        if (!passwordEncoder.matches(request.currentPassword(), record.getPasswordHash())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED,
                    "Current password is incorrect. Please verify and try again.");
        }
        if (request.newPassword().equals(request.currentPassword())) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "New password must be different from your current password.");
        }
        if (!request.newPassword().equals(request.confirmPassword())) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "New password and confirmation password do not match.");
        }

        record.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        record.setTokenVersion(record.getTokenVersion() + 1);
        record.setUpdatedAt(DateTimeUtils.nowIso());
        users.save(record);
        logout(token);
        return new Dtos.TokenData(jwtService.generate(record));
    }

    @Transactional
    public Dtos.ForgotPasswordData forgotPassword(Dtos.ForgotPasswordRequest request) {
        String email = request.email().trim().toLowerCase();
        User user = users.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,
                        "No registered student account was found with that email address."));

        String now = DateTimeUtils.nowIso();
        resetTokens.markUnusedAsUsed(user.getUserId(), now);

        String rawToken = UUID.randomUUID().toString().replace("-", "")
                + UUID.randomUUID().toString().replace("-", "");
        String hash = sha256(rawToken);
        PasswordResetToken reset = new PasswordResetToken();
        reset.setResetId(UUID.randomUUID().toString());
        reset.setUser(user);
        reset.setTokenHash(hash);
        reset.setCreatedAt(now);
        reset.setExpiresAt(Instant.now().plus(15, ChronoUnit.MINUTES).toString());
        resetTokens.save(reset);

        return new Dtos.ForgotPasswordData(user.getEmail(),
                new Dtos.DevResetDto(rawToken, "/reset-password?token=" + rawToken, 15, reset.getExpiresAt()));
    }

    public Dtos.ResetTokenData verifyResetToken(String rawToken) {
        PasswordResetToken reset = resetTokens.findByTokenHash(sha256(rawToken))
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST,
                        "Invalid or unrecognized password recovery token."));
        if (reset.getUsedAt() != null) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "This password recovery link has already been used. Please request a new one.");
        }
        if (Instant.parse(reset.getExpiresAt()).isBefore(Instant.now())) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "This password recovery token has expired. Please request a new one.");
        }
        return new Dtos.ResetTokenData(reset.getUser().getEmail(), reset.getUser().getFullName(),
                reset.getExpiresAt());
    }

    @Transactional
    public void resetPassword(Dtos.ResetPasswordRequest request) {
        PasswordResetToken reset = resetTokens.findByTokenHash(sha256(request.token().trim()))
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST,
                        "Invalid or unrecognized password recovery token."));
        if (reset.getUsedAt() != null) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "This password recovery token has already been used. Please request a new recovery link.");
        }
        if (Instant.parse(reset.getExpiresAt()).isBefore(Instant.now())) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "This password recovery token has expired. Please request a new recovery link.");
        }
        if (!request.newPassword().equals(request.confirmPassword())) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "New password and confirmation password do not match.");
        }

        User user = reset.getUser();
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.setTokenVersion(user.getTokenVersion() + 1);
        user.setUpdatedAt(DateTimeUtils.nowIso());
        users.save(user);
        reset.setUsedAt(DateTimeUtils.nowIso());
        resetTokens.save(reset);
    }

    public Dtos.GoogleUrlResponse googleUrl() {
        if (!googleAuthService.isGoogleConfigured()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Google sign-in is not configured. Add GOOGLE_CLIENT_ID, GOOGLE_CLIENT_SECRET, and GOOGLE_REDIRECT_URI to backend/.env.");
        }
        String state = googleAuthService.createState();
        return new Dtos.GoogleUrlResponse(googleAuthService.buildAuthUrl(state), state,
                properties.getGoogle().getRedirectUri());
    }

    public Dtos.AuthResponse googleAuth(Dtos.GoogleAuthRequest request) {
        String code = request.code() == null ? "" : request.code().trim();
        String providedIdToken = request.idToken() == null ? "" : request.idToken().trim();
        String state = request.state() == null ? "" : request.state().trim();
        if (code.isEmpty() && providedIdToken.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "A Google authorization code or identity token is required.");
        }

        String idToken;
        List<String> audiences = new ArrayList<>();
        if (!providedIdToken.isEmpty()) {
            if (!googleAuthService.isAndroidGoogleConfigured()) {
                throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                        "Android Google sign-in is not configured. Add GOOGLE_ANDROID_CLIENT_ID to backend/.env.");
            }
            idToken = providedIdToken;
            audiences.add(properties.getGoogle().getAndroidClientId());
            if (properties.getGoogle().getClientId() != null
                    && !properties.getGoogle().getClientId().isBlank()) {
                audiences.add(properties.getGoogle().getClientId());
            }
        } else {
            if (!googleAuthService.isGoogleConfigured()) {
                throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                        "Google sign-in is not configured. Add GOOGLE_CLIENT_ID, GOOGLE_CLIENT_SECRET, and GOOGLE_REDIRECT_URI to backend/.env.");
            }
            googleAuthService.verifyState(state);
            idToken = googleAuthService.exchangeCodeForIdToken(code);
            audiences.add(properties.getGoogle().getClientId());
        }

        GoogleAuthService.GoogleProfile profile = googleAuthService.verifyIdToken(idToken, audiences);
        String now = DateTimeUtils.nowIso();
        User user = users.findByGoogleId(profile.sub())
                .or(() -> users.findByEmailIgnoreCase(profile.email()))
                .orElse(null);

        if (user != null && user.getGoogleId() != null && !user.getGoogleId().equals(profile.sub())) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "This email is already linked to a different Google account.");
        }

        if (user == null) {
            String fullName = (profile.name() == null || profile.name().isBlank()
                    ? profile.email().split("@")[0] : profile.name()).trim();
            if (fullName.length() > 100) fullName = fullName.substring(0, 100);
            if (fullName.length() < 2) fullName = "Google Student";

            User created = new User();
            created.setUserId(UUID.randomUUID().toString());
            created.setGoogleId(profile.sub());
            created.setEmail(profile.email());
            created.setFullName(fullName);
            created.setPasswordHash(passwordEncoder.encode(UUID.randomUUID().toString()));
            created.setRole("student");
            created.setProfilePictureUrl(googleAvatar(profile.picture(), fullName));
            created.setCreatedAt(now);
            created.setUpdatedAt(now);
            created.setLastLoginAt(now);
            created.setTokenVersion(0);
            try {
                user = users.saveAndFlush(created);
            } catch (DataIntegrityViolationException error) {
                user = users.findByGoogleId(profile.sub())
                        .or(() -> users.findByEmailIgnoreCase(profile.email()))
                        .orElseThrow(() -> new ApiException(HttpStatus.INTERNAL_SERVER_ERROR,
                                "An error occurred during Google sign-in."));
            }
        } else if (user.getGoogleId() == null) {
            user.setGoogleId(profile.sub());
            user.setUpdatedAt(now);
        }

        user.setLastLoginAt(now);
        users.save(user);
        return new Dtos.AuthResponse(jwtService.generate(user), toUserDto(user),
                attachMetrics(profiles.findByUserUserId(user.getUserId()).orElse(null), user.getUserId()));
    }

    private Dtos.OjtProfileDto attachMetrics(OjtProfile profile, String userId) {
        if (profile == null) return null;
        Dtos.MetricsDto metrics = metricsService.getMetrics(userId);
        return toProfileDto(profile, metrics.renderedHours(), metrics.estimatedCompletionDate());
    }

    public Dtos.UserDto toUserDto(User user) {
        return new Dtos.UserDto(
                user.getUserId(),
                user.getFullName(),
                user.getEmail(),
                user.getRole(),
                user.getProfilePictureUrl(),
                user.getStudentIdNumber(),
                user.getContactNumber(),
                user.getAcademicProgram(),
                user.getCreatedAt(),
                user.getUpdatedAt() == null ? user.getCreatedAt() : user.getUpdatedAt(),
                user.getLastLoginAt());
    }

    public Dtos.OjtProfileDto toProfileDto(OjtProfile profile, double renderedHours, String estimatedCompletionDate) {
        return new Dtos.OjtProfileDto(
                profile.getProfileId(),
                profile.getUser().getUserId(),
                profile.getCompanyName(),
                profile.getRequiredHours(),
                renderedHours,
                profile.getStartDate(),
                profile.getWorkingDays(),
                estimatedCompletionDate,
                profile.getUpdatedAt());
    }

    private String avatar(String name) {
        return "https://ui-avatars.com/api/?name=" + URLEncoder.encode(name, StandardCharsets.UTF_8)
                + "&background=0D9488&color=fff";
    }

    private String googleAvatar(String picture, String name) {
        if (picture != null && picture.matches("^https?://.+") && picture.length() <= 500) {
            return picture;
        }
        return avatar(name);
    }

    private String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception error) {
            throw new IllegalStateException("Unable to hash token", error);
        }
    }
}
