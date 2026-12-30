package com.internlog.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "users", uniqueConstraints = {
        @UniqueConstraint(name = "uk_users_email", columnNames = "email"),
        @UniqueConstraint(name = "uk_users_google_id", columnNames = "google_id")
})
@Getter
@Setter
@NoArgsConstructor
public class User {
    @Id
    @Column(name = "user_id", length = 36)
    private String userId;

    @Column(name = "google_id", length = 255)
    private String googleId;

    @Column(nullable = false, length = 255)
    private String email;

    @Column(name = "full_name", nullable = false, length = 100)
    private String fullName;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    // Null is deliberately treated as UNKNOWN / unverified for legacy rows.
    @Column(name = "password_state", length = 12)
    private String passwordState;

    @Column(name = "email_verified")
    private Boolean emailVerified;

    @Column(name = "email_verified_at", length = 40)
    private String emailVerifiedAt;

    @Column(nullable = false, length = 20)
    private String role = "student";

    @Column(name = "profile_picture_url", length = 500)
    private String profilePictureUrl;

    @Column(name = "student_id_number", length = 30)
    private String studentIdNumber;

    @Column(name = "contact_number", length = 20)
    private String contactNumber;

    @Column(name = "academic_program", length = 120)
    private String academicProgram;

    @Column(name = "created_at", nullable = false, length = 40)
    private String createdAt;

    @Column(name = "updated_at", length = 40)
    private String updatedAt;

    @Column(name = "last_login_at", length = 40)
    private String lastLoginAt;

    @Column(name = "token_version", nullable = false)
    private int tokenVersion = 0;
}
