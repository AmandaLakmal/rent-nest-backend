package com.rentnest.rentnest.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import java.time.Instant;

@Getter
@Entity
@Table(name = "user_tours")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserTour extends CompanyEntity {
    private Long userId;
    private String tourKey;
    private Instant completedAt;

    public UserTour(Long companyId, Long userId, String tourKey, Instant completedAt) {
        super(companyId);
        this.userId = userId;
        this.tourKey = tourKey;
        this.completedAt = completedAt;
    }
}
