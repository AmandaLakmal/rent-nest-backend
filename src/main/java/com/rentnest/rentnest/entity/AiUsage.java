package com.rentnest.rentnest.entity;

import com.rentnest.rentnest.entity.enums.AiFeature;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** How often a user called one AI feature on one day. */
@Getter
@Entity
@Table(name = "ai_usage")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AiUsage extends CompanyEntity {
    private Long userId;
    @Enumerated(EnumType.STRING)
    private AiFeature feature;
    private LocalDate usedOn;
    private int calls;
}
