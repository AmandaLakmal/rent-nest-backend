package com.rentnest.rentnest.repository;

import com.rentnest.rentnest.entity.LeaseClause;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface LeaseClauseRepository extends JpaRepository<LeaseClause, Long> {
    List<LeaseClause> findByCompanyIdAndLeaseIdOrderByClauseNumber(Long companyId, Long leaseId);

    @Modifying
    @Query("delete from LeaseClause c where c.companyId = :companyId and c.leaseId = :leaseId")
    void removeAll(Long companyId, Long leaseId);
}
