package com.rentnest.rentnest.repository;

import com.rentnest.rentnest.entity.InspectionPhoto;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InspectionPhotoRepository extends JpaRepository<InspectionPhoto, Long> {
    List<InspectionPhoto> findByCompanyIdAndItemIdInOrderById(Long companyId, Collection<Long> itemIds);
}
