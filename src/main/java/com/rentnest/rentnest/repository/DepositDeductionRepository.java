package com.rentnest.rentnest.repository;

import com.rentnest.rentnest.entity.DepositDeduction;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface DepositDeductionRepository extends JpaRepository<DepositDeduction, Long> {
    List<DepositDeduction> findByCompanyIdAndLeaseIdOrderById(Long companyId, Long leaseId);

    @Query("select d.leaseId from DepositDeduction d where d.id = :id and d.companyId = :companyId")
    Optional<Long> findLeaseId(Long id, Long companyId);

    Optional<DepositDeduction> findByIdAndCompanyId(Long id, Long companyId);
}
