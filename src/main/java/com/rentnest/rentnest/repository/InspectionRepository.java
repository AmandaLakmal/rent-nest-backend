package com.rentnest.rentnest.repository;

import com.rentnest.rentnest.entity.Inspection;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface InspectionRepository extends JpaRepository<Inspection, Long> {
    List<Inspection> findByCompanyIdAndLeaseId(Long companyId, Long leaseId);

    /** Locks the record, so it cannot change while the tenant acknowledges it. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Inspection i where i.id = :id and i.companyId = :companyId")
    Optional<Inspection> findForChange(Long id, Long companyId);
}
