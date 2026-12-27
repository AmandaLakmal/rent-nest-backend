package com.rentnest.rentnest.entity;

import com.rentnest.rentnest.entity.enums.TokenType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.sql.Types;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;

@Getter
@Setter
@Entity
@Table(name = "user_tokens")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserToken extends CompanyEntity {
    private Long userId;

    @Enumerated(EnumType.STRING)
    private TokenType type;

    @JdbcTypeCode(Types.CHAR)
    @Column(length = 64)
    private String tokenHash;

    private Instant expiresAt;
    private Instant usedAt;

    public UserToken(User user, TokenType type, String tokenHash, Instant expiresAt) {
        super(user.getCompanyId());
        this.userId = user.getId();
        this.type = type;
        this.tokenHash = tokenHash;
        this.expiresAt = expiresAt;
    }
}
