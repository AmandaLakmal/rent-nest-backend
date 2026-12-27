package com.rentnest.rentnest.repository;

import com.rentnest.rentnest.entity.RepairSuggestion;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Use it only with a repair that was already checked. */
public interface RepairSuggestionRepository extends JpaRepository<RepairSuggestion, Long> {
    Optional<RepairSuggestion> findByCompanyIdAndRequestId(Long companyId, Long requestId);
}
