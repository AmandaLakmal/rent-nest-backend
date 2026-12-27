package com.rentnest.rentnest.repository;

import com.rentnest.rentnest.entity.AiUsage;
import com.rentnest.rentnest.entity.enums.AiFeature;
import java.time.LocalDate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface AiUsageRepository extends JpaRepository<AiUsage, Long> {
    /** One statement, so two calls at the same moment are both counted. */
    @Modifying
    @Query(nativeQuery = true, value = "insert into ai_usage (company_id, user_id, feature, used_on, calls, created_at)"
            + " values (:companyId, :userId, :feature, :day, 1, utc_timestamp(6)) on duplicate key update calls = calls + 1")
    void count(Long companyId, Long userId, String feature, LocalDate day);

    @Query("select a.calls from AiUsage a where a.companyId = :companyId and a.userId = :userId"
            + " and a.feature = :feature and a.usedOn = :day")
    int callsOn(Long companyId, Long userId, AiFeature feature, LocalDate day);
}
