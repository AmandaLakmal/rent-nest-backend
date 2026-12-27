package com.rentnest.rentnest.repository;

import static com.rentnest.rentnest.security.PropertyScope.VISIBLE;

import com.rentnest.rentnest.entity.Enquiry;
import com.rentnest.rentnest.entity.enums.EnquiryStatus;
import com.rentnest.rentnest.security.PropertyScope;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface EnquiryRepository extends JpaRepository<Enquiry, Long> {
    interface EnquiryRow {
        Enquiry getEnquiry();

        String getUnitName();

        String getPropertyName();
    }

    String ROWS = "select e as enquiry, u.name as unitName, p.name as propertyName from Enquiry e"
            + " join Unit u on u.id = e.unitId join Property p on p.id = u.propertyId where ";

    @Query(ROWS + "(:status is null or e.status = :status) and " + VISIBLE)
    Page<EnquiryRow> findVisible(EnquiryStatus status, PropertyScope scope, Pageable pageable);

    @Query(ROWS + "e.id = :id and " + VISIBLE)
    Optional<EnquiryRow> findVisible(Long id, PropertyScope scope);
}
