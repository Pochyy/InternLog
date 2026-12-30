package com.internlog.service;

import com.internlog.common.ApiException;
import com.internlog.common.DateTimeUtils;
import com.internlog.domain.OjtProfile;
import com.internlog.domain.User;
import com.internlog.dto.Dtos;
import com.internlog.repo.OjtProfileRepository;
import com.internlog.repo.UserRepository;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {
    private final UserRepository users;
    private final OjtProfileRepository profiles;
    private final MetricsService metricsService;

    public UserService(UserRepository users, OjtProfileRepository profiles, MetricsService metricsService) {
        this.users = users;
        this.profiles = profiles;
        this.metricsService = metricsService;
    }

    public Dtos.UserProfileResponse getProfile(User user) {
        return new Dtos.UserProfileResponse(toDto(user),
                attachMetrics(profiles.findByUserUserId(user.getUserId()).orElse(null), user.getUserId()));
    }

    public Dtos.UserProfileResponse getProfileById(User current, String targetId) {
        if (targetId != null && !targetId.equals(current.getUserId())) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    "Access denied. You are not authorized to view another user's profile.");
        }
        return getProfile(current);
    }

    @Transactional
    public Dtos.UserUpdateResponse updateProfile(User user, Dtos.UserProfileUpdateRequest request) {
        String email = request.email().trim().toLowerCase();
        user = users.lockById(user.getUserId()).orElseThrow();
        if (!email.equalsIgnoreCase(user.getEmail())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Use the verified email change workflow to change your email.");
        }
        Optional<User> duplicateEmail = users.findByEmailIgnoreCase(email);
        if (duplicateEmail.isPresent() && !duplicateEmail.get().getUserId().equals(user.getUserId())) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "This email address is already associated with another account.");
        }

        String ownerId = user.getUserId();
        String studentId = trimToNull(request.studentIdNumber());
        if (studentId != null) {
            if (!studentId.matches("^[A-Za-z0-9-]{4,30}$")) {
                throw new ApiException(HttpStatus.BAD_REQUEST,
                        "Student ID Number must be 4-30 characters using letters, numbers, or hyphens (e.g., 2023-10482).");
            }
            Optional<User> duplicateId = users.findAll().stream()
                    .filter(other -> !other.getUserId().equals(ownerId))
                    .filter(other -> studentId.equalsIgnoreCase(other.getStudentIdNumber()))
                    .findFirst();
            if (duplicateId.isPresent()) {
                throw new ApiException(HttpStatus.CONFLICT,
                        "This Student ID Number is already registered to another student.");
            }
        }

        String contact = trimToNull(request.contactNumber());
        if (contact != null && !contact.matches("^[0-9+\\-\\s()]{7,20}$")) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Contact Number must be 7-20 digits and may include +, -, spaces, or parentheses.");
        }

        String program = trimToNull(request.academicProgram());
        if (program != null && (program.length() < 2 || program.length() > 120)) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Academic Program / Department must be between 2 and 120 characters long.");
        }

        String avatar = trimToNull(request.profilePictureUrl());
        if (avatar != null && (!avatar.matches("^https?://.+") || avatar.length() > 500)) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Profile Picture URL must be a valid http:// or https:// web address.");
        }
        if (avatar == null) {
            String currentAvatar = user.getProfilePictureUrl();
            avatar = currentAvatar == null || currentAvatar.contains("ui-avatars.com/api/")
                    ? "https://ui-avatars.com/api/?name="
                    + URLEncoder.encode(request.fullName().trim(), StandardCharsets.UTF_8)
                    + "&background=0D9488&color=fff"
                    : currentAvatar;
        }

        user.setFullName(request.fullName().trim());
        user.setEmail(email);
        user.setStudentIdNumber(studentId);
        user.setContactNumber(contact);
        user.setAcademicProgram(program);
        user.setProfilePictureUrl(avatar);
        user.setUpdatedAt(DateTimeUtils.nowIso());
        users.save(user);

        return new Dtos.UserUpdateResponse(toDto(user));
    }

    private Dtos.UserDto toDto(User user) {
        return new Dtos.UserDto(
                user.getUserId(), user.getFullName(), user.getEmail(), user.getRole(),
                user.getProfilePictureUrl(), user.getStudentIdNumber(), user.getContactNumber(),
                user.getAcademicProgram(), user.getCreatedAt(),
                user.getUpdatedAt() == null ? user.getCreatedAt() : user.getUpdatedAt(),
                user.getLastLoginAt(), Boolean.TRUE.equals(user.getEmailVerified()), user.getPasswordState() == null ? "UNKNOWN" : user.getPasswordState(), user.getGoogleId() != null);
    }

    private Dtos.OjtProfileDto attachMetrics(OjtProfile profile, String userId) {
        if (profile == null) return null;
        Dtos.MetricsDto metrics = metricsService.getMetrics(userId);
        return new Dtos.OjtProfileDto(
                profile.getProfileId(), profile.getUser().getUserId(), profile.getCompanyName(),
                profile.getRequiredHours(), metrics.renderedHours(), profile.getStartDate(),
                profile.getWorkingDays(), metrics.estimatedCompletionDate(), profile.getUpdatedAt());
    }

    private String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
