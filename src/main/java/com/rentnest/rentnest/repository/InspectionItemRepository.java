package com.rentnest.rentnest.repository;

import com.rentnest.rentnest.entity.InspectionItem;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InspectionItemRepository extends JpaRepository<InspectionItem, Long> {
    List<InspectionItem> findByCompanyIdAndInspectionIdOrderBySortOrderAscIdAsc(Long companyId, Long inspectionId);
}
