package com.rentnest.rentnest.repository;

import com.rentnest.rentnest.entity.PropertyManager;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface PropertyManagerRepository extends JpaRepository<PropertyManager, Long> {
    List<PropertyManager> findByCompanyIdAndPropertyId(Long companyId, Long propertyId);

    @Modifying
    @Query("delete from PropertyManager m where m.companyId = :companyId and m.propertyId = :propertyId")
    void removeAll(Long companyId, Long propertyId);
}
