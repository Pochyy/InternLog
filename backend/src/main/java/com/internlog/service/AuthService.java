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
    private final org.springframework.context.ApplicationEventPublisher events;
    private final java.security.SecureRandom random = new java.security.SecureRandom();
    private static final String RESET = "RESET", VERIFY = "VERIFY", EMAIL_CHANGE = "EMAIL_CHANGE";

    public AuthService(UserRepository users, OjtProfileRepository profiles,
                       RevokedTokenRepository revokedTokens, PasswordResetTokenRepository resetTokens,
                       PasswordEncoder passwordEncoder, JwtService jwtService,
                       MetricsService metricsService, GoogleAuthService googleAuthService,
                       AppProperties properties, org.springframework.context.ApplicationEventPublisher events) {
        this.users = users;
        this.profiles = profiles;
        this.revokedTokens = revokedTokens;
        this.resetTokens = resetTokens;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.metricsService = metricsService;
        this.googleAuthService = googleAuthService;
        this.properties = properties; this.events = events;
    }

    @Transactional
    public Dtos.AuthResponse register(Dtos.RegisterRequest request) {
        String email = request.email().trim().toLowerCase(java.util.Locale.ROOT);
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
        user.setPasswordHash(encodePassword(request.password()));
        user.setPasswordState("ENABLED");
        user.setEmailVerified(false);
        user.setRole("student");
        user.setProfilePictureUrl(avatar(fullName));
        user.setCreatedAt(now);
        user.setUpdatedAt(now);
        user.setLastLoginAt(now);
        user.setTokenVersion(0);
        users.save(user);

        issue(user, VERIFY, email);
        return session(user, "password", System.currentTimeMillis());
    }

    @Transactional
    public Dtos.AuthResponse login(Dtos.LoginRequest request) {
        String email = request.email().trim().toLowerCase(java.util.Locale.ROOT);
        User user = users.lockByEmail(email)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED,
                        "Invalid email or password. Please check your credentials and try again."));
        if (!user.getEmail().equalsIgnoreCase(email) || "DISABLED".equals(user.getPasswordState())
                || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED,
                    "Invalid email or password. Please check your credentials and try again.");
        }

        String now = DateTimeUtils.nowIso();
        user.setPasswordState("ENABLED");
        user.setLastLoginAt(now);
        users.save(user);
        if (!Boolean.TRUE.equals(user.getEmailVerified())) issue(user, VERIFY, user.getEmail());
        return session(user, "password", System.currentTimeMillis());
    }
    public void logout(String token) {
        if (token == null || token.isBlank() || revokedTokens.existsByToken(sha256(token))) return;
        long expiresAt;
        try {
            expiresAt = jwtService.expiresAtEpoch(token);
        } catch (Exception error) {
            expiresAt = Instant.now().plus(24, ChronoUnit.HOURS).toEpochMilli();
        }
        RevokedToken revoked = new RevokedToken();
        revoked.setToken(sha256(token));
        revoked.setRevokedAt(DateTimeUtils.nowIso());
        revoked.setExpiresAt(Instant.ofEpochMilli(expiresAt).toString());
        revokedTokens.save(revoked);
    }

    public Dtos.MeResponse me(User user) {
        return new Dtos.MeResponse(toUserDto(user), !Boolean.TRUE.equals(user.getEmailVerified()) ? null :
                attachMetrics(profiles.findByUserUserId(user.getUserId()).orElse(null), user.getUserId()));
    }

    @Transactional
    public Dtos.TokenData changePassword(User user, String token, Dtos.ChangePasswordRequest request) {
        User record = users.lockById(user.getUserId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User account not found."));
        if (record.getTokenVersion() != user.getTokenVersion()) throw new ApiException(HttpStatus.UNAUTHORIZED, "Session expired.");
        if ("DISABLED".equals(record.getPasswordState()) || !passwordEncoder.matches(request.currentPassword(), record.getPasswordHash())) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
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

        record.setPasswordHash(encodePassword(request.newPassword()));
        record.setPasswordState("ENABLED");
        resetTokens.markUnusedAsUsed(record.getUserId(), DateTimeUtils.nowIso());
        record.setTokenVersion(record.getTokenVersion() + 1);
        record.setUpdatedAt(DateTimeUtils.nowIso());
        users.save(record);
        logout(token);
        return new Dtos.TokenData(jwtService.generate(record));
    }

    @Transactional
    public Dtos.ForgotPasswordData forgotPassword(Dtos.ForgotPasswordRequest request) {
        users.lockByEmail(request.email().trim().toLowerCase(java.util.Locale.ROOT)).ifPresent(user -> {
            if (user.getEmail().equalsIgnoreCase(request.email().trim())
                    && Boolean.TRUE.equals(user.getEmailVerified()) && "ENABLED".equals(user.getPasswordState())) {
                issue(user, RESET, user.getEmail());
            }
        });
        return new Dtos.ForgotPasswordData("If eligible, an email will arrive. For legacy accounts sign in with an existing credential or contact support.");
    }

    private void issue(User user, String purpose, String targetEmail) {
        Instant now = Instant.now();
        var previous = resetTokens.findFirstByUserUserIdAndPurposeOrderByCreatedAtDesc(user.getUserId(), purpose);
        if (previous.isPresent() && Instant.parse(previous.get().getCreatedAt()).plusSeconds(60).isAfter(now)) return;
        resetTokens.invalidatePurpose(user.getUserId(), purpose, now.toString());
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String raw = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        PasswordResetToken record = new PasswordResetToken();
        record.setResetId(UUID.randomUUID().toString());
        record.setUser(user);
        record.setPurpose(purpose);
        record.setTargetEmail(targetEmail);
        record.setTokenHash(sha256(raw));
        record.setCreatedAt(now.toString());
        record.setExpiresAt(now.plus(15, ChronoUnit.MINUTES).toString());
        resetTokens.save(record);
        events.publishEvent(new AccountMailService.Delivery(targetEmail, purpose, raw));
    }

    private PasswordResetToken validToken(String rawToken, String... purposes) {
        PasswordResetToken reset = resetTokens.findByTokenHash(sha256(rawToken.trim()))
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Invalid or expired code."));
        if (!java.util.Arrays.asList(purposes).contains(reset.getPurpose()) || reset.getUsedAt() != null
                || !Instant.parse(reset.getExpiresAt()).isAfter(Instant.now())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid or expired code.");
        }
        return reset;
    }

    public Dtos.ResetTokenData verifyResetToken(String rawToken) {
        PasswordResetToken reset = validToken(rawToken, RESET);
        return new Dtos.ResetTokenData("", "", reset.getExpiresAt());
    }

    @Transactional
    public void resetPassword(Dtos.ResetPasswordRequest request) {
        PasswordResetToken reset = validToken(request.token(), RESET);
        User user = users.lockById(reset.getUser().getUserId()).orElseThrow();
        if (!Boolean.TRUE.equals(user.getEmailVerified()) || !"ENABLED".equals(user.getPasswordState())
                || !user.getEmail().equalsIgnoreCase(reset.getTargetEmail())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid or expired recovery code.");
        }
        if (!request.newPassword().equals(request.confirmPassword())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "New password and confirmation do not match.");
        }
        consume(reset);
        user.setPasswordHash(encodePassword(request.newPassword()));
        user.setTokenVersion(user.getTokenVersion() + 1);
        user.setUpdatedAt(DateTimeUtils.nowIso());
        resetTokens.markUnusedAsUsed(user.getUserId(), DateTimeUtils.nowIso());
        users.save(user);
    }

    private void consume(PasswordResetToken token) {
        if (!Instant.parse(token.getExpiresAt()).isAfter(Instant.now())
                || resetTokens.consume(token.getTokenHash(), DateTimeUtils.nowIso()) != 1) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid or used code.");
        }
    }

    private User currentLocked(User principal) {
        User user = users.lockById(principal.getUserId()).orElseThrow();
        if (user.getTokenVersion() != principal.getTokenVersion())
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Session expired.");
        return user;
    }

    private Claims requireRecent(String token, User user) {
        var claims = jwtService.parse(token);
        Number time = claims.get("auth_time", Number.class);
        if (time == null || System.currentTimeMillis() - time.longValue() > 5 * 60 * 1000L
                || !user.getUserId().equals(claims.get("user_id", String.class))) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Sign in again before changing account security settings.");
        }
        return claims;
    }

    @Transactional
    public void resendVerification(User principal) {
        User user = currentLocked(principal);
        if (!Boolean.TRUE.equals(user.getEmailVerified())) issue(user, VERIFY, user.getEmail());
    }

    @Transactional
    public void requestEmailChange(User principal, String token, String email) {
        User user = currentLocked(principal);
        requireRecent(token, user);
        String target = email.trim().toLowerCase(java.util.Locale.ROOT);
        if (users.findByEmailIgnoreCase(target).filter(other -> !other.getUserId().equals(user.getUserId())).isPresent())
            throw new ApiException(HttpStatus.CONFLICT, "Email cannot be used.");
        issue(user, EMAIL_CHANGE, target);
    }

    @Transactional
    public Dtos.AuthResponse verifyEmail(User principal, String token, String code) {
        User user = currentLocked(principal);
        PasswordResetToken record = validToken(code, VERIFY, EMAIL_CHANGE);
        if (!record.getUser().getUserId().equals(user.getUserId()))
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid or expired code.");
        if (VERIFY.equals(record.getPurpose()) && !user.getEmail().equalsIgnoreCase(record.getTargetEmail()))
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid or expired code.");
        if (EMAIL_CHANGE.equals(record.getPurpose())) {
            requireRecent(token, user);
            if (users.findByEmailIgnoreCase(record.getTargetEmail()).filter(other -> !other.getUserId().equals(user.getUserId())).isPresent())
                throw new ApiException(HttpStatus.CONFLICT, "Email cannot be used.");
            user.setEmail(record.getTargetEmail());
        }
        consume(record);
        user.setEmailVerified(true);
        user.setEmailVerifiedAt(DateTimeUtils.nowIso());
        user.setTokenVersion(user.getTokenVersion() + 1);
        user.setUpdatedAt(DateTimeUtils.nowIso());
        resetTokens.markUnusedAsUsed(user.getUserId(), DateTimeUtils.nowIso());
        users.saveAndFlush(user);
        var claims = jwtService.parse(token);
        Number time = claims.get("auth_time", Number.class);
        return session(user, claims.get("auth_method", String.class), time == null ? 0L : time.longValue());
    }

    @Transactional
    public Dtos.AuthResponse enablePassword(User principal, String token, String password) {
        User user = currentLocked(principal);
        var claims = requireRecent(token, user);
        if (!"google".equals(claims.get("auth_method", String.class)) || user.getGoogleId() == null
                || !Boolean.TRUE.equals(user.getEmailVerified()) || "ENABLED".equals(user.getPasswordState())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Sign in using Google and verify your email to enable a password.");
        }
        user.setPasswordHash(encodePassword(password));
        user.setPasswordState("ENABLED");
        user.setTokenVersion(user.getTokenVersion() + 1);
        resetTokens.markUnusedAsUsed(user.getUserId(), DateTimeUtils.nowIso());
        users.save(user);
        return session(user, "google", ((Number) claims.get("auth_time")).longValue());
    }

    private Dtos.AuthResponse session(User user, String method, long time) {
        return new Dtos.AuthResponse(jwtService.generate(user, method, time), toUserDto(user),
                Boolean.TRUE.equals(user.getEmailVerified())
                        ? attachMetrics(profiles.findByUserUserId(user.getUserId()).orElse(null), user.getUserId()) : null);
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

    private GoogleAuthService.GoogleProfile googleProfile(Dtos.GoogleAuthRequest request, String linkUser) {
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
            if (linkUser == null) googleAuthService.verifyState(state);
            else {
                try {
                    Claims claims = jwtService.parse(state);
                    if (!"google_link".equals(claims.get("purpose", String.class))
                            || !linkUser.equals(claims.get("link_user", String.class))) throw new IllegalArgumentException();
                } catch (Exception e) { throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid account-link state."); }
            }
            idToken = googleAuthService.exchangeCodeForIdToken(code);
            audiences.add(properties.getGoogle().getClientId());
        }

        return googleAuthService.verifyIdToken(idToken, audiences);
    }

    @Transactional
    public Dtos.AuthResponse googleAuth(Dtos.GoogleAuthRequest request) {
        var profile = googleProfile(request, null);
        User user = users.lockByGoogleId(profile.sub()).orElse(null);
        String now = DateTimeUtils.nowIso();
        if (user == null) {
            if (users.findByEmailIgnoreCase(profile.email()).isPresent())
                throw new ApiException(HttpStatus.CONFLICT, "Sign in to your existing InternLog account, then explicitly link Google.");
            String name = profile.name() == null || profile.name().isBlank() ? "Google Student" : profile.name().trim();
            User created = new User();
            created.setUserId(UUID.randomUUID().toString());
            created.setGoogleId(profile.sub());
            created.setEmail(profile.email());
            created.setFullName(name.substring(0, Math.min(name.length(), 100)));
            created.setPasswordHash(passwordEncoder.encode(UUID.randomUUID().toString()));
            created.setPasswordState("DISABLED");
            created.setEmailVerified(false);
            created.setRole("student");
            created.setProfilePictureUrl(googleAvatar(profile.picture(), name));
            created.setCreatedAt(now);
            created.setUpdatedAt(now);
            created.setLastLoginAt(now);
            try { user = users.saveAndFlush(created); }
            catch (DataIntegrityViolationException e) {
                throw new ApiException(HttpStatus.CONFLICT, "Account already exists. Retry sign-in or link explicitly.");
            }
        } else {
            if (!profile.sub().equals(user.getGoogleId())) throw new ApiException(HttpStatus.CONFLICT, "Google identity changed.");
        }
        user.setLastLoginAt(now);
        users.save(user);
        if (!Boolean.TRUE.equals(user.getEmailVerified())) issue(user, VERIFY, user.getEmail());
        return session(user, "google", System.currentTimeMillis());
    }

    public Dtos.GoogleUrlResponse linkGoogleUrl(User principal, String token) {
        requireRecent(token, principal);
        if (!googleAuthService.isGoogleConfigured()) throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Google sign-in is not configured.");
        String state = jwtService.createState(principal.getUserId());
        return new Dtos.GoogleUrlResponse(googleAuthService.buildAuthUrl(state), state, properties.getGoogle().getRedirectUri());
    }

    @Transactional
    public Dtos.AuthResponse linkGoogle(User principal, String token, Dtos.GoogleAuthRequest request) {
        requireRecent(token, principal);
        var profile = googleProfile(request, principal.getUserId());
        User user = currentLocked(principal);
        if (!Boolean.TRUE.equals(user.getEmailVerified()) || !user.getEmail().equalsIgnoreCase(profile.email()))
            throw new ApiException(HttpStatus.CONFLICT, "Google email must match your verified InternLog email.");
        if (user.getGoogleId() != null && !user.getGoogleId().equals(profile.sub()))
            throw new ApiException(HttpStatus.CONFLICT, "A different Google identity is already linked.");
        if (users.findByGoogleId(profile.sub()).filter(other -> !other.getUserId().equals(user.getUserId())).isPresent())
            throw new ApiException(HttpStatus.CONFLICT, "Google identity is already linked.");
        user.setGoogleId(profile.sub());
        user.setTokenVersion(user.getTokenVersion() + 1);
        resetTokens.markUnusedAsUsed(user.getUserId(), DateTimeUtils.nowIso());
        users.saveAndFlush(user);
        var claims = jwtService.parse(token);
        return session(user, claims.get("auth_method", String.class), ((Number) claims.get("auth_time")).longValue());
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
                user.getLastLoginAt(), Boolean.TRUE.equals(user.getEmailVerified()), user.getPasswordState() == null ? "UNKNOWN" : user.getPasswordState(), user.getGoogleId() != null);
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

    private String encodePassword(String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72)
            throw new ApiException(HttpStatus.BAD_REQUEST, "Password is too long for this password hashing method.");
        return passwordEncoder.encode(password);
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
