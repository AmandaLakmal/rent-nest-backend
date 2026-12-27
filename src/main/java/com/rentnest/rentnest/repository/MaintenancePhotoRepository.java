package com.rentnest.rentnest.repository;

import com.rentnest.rentnest.entity.MaintenancePhoto;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MaintenancePhotoRepository extends JpaRepository<MaintenancePhoto, Long> {
    List<MaintenancePhoto> findByCompanyIdAndRequestIdOrderById(Long companyId, Long requestId);
}
