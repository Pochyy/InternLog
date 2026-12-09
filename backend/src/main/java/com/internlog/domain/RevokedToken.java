package com.internlog.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "revoked_tokens")
@Getter
@Setter
@NoArgsConstructor
public class RevokedToken {
    @Id
    @Column(length = 512)
    private String token;

    @Column(name = "revoked_at", nullable = false, length = 40)
    private String revokedAt;

    @Column(name = "expires_at", length = 40)
    private String expiresAt;
}
