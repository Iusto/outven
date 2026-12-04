package com.example.outven.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.Getter;

@Entity
@Table(name = "outven_password_reset")
@Getter
public class PasswordReset {
    @Id
    @Column(name = "member_id")
    private String memberId;
    @Column(name = "token_digest", nullable = false, length = 64)
    private String tokenDigest;
    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    protected PasswordReset() {}

    public PasswordReset(String memberId, String tokenDigest, LocalDateTime expiresAt) {
        this.memberId = memberId;
        this.tokenDigest = tokenDigest;
        this.expiresAt = expiresAt;
    }
}
