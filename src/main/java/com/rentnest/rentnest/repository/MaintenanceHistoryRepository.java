package com.rentnest.rentnest.repository;

import com.rentnest.rentnest.entity.MaintenanceHistory;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MaintenanceHistoryRepository extends JpaRepository<MaintenanceHistory, Long> {
    List<MaintenanceHistory> findByCompanyIdAndRequestIdOrderById(Long companyId, Long requestId);
}
