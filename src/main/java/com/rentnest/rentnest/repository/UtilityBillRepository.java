package com.rentnest.rentnest.repository;

import static com.rentnest.rentnest.security.PropertyScope.VISIBLE;

import com.rentnest.rentnest.entity.Property;
import com.rentnest.rentnest.entity.UtilityBill;
import com.rentnest.rentnest.security.PropertyScope;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface UtilityBillRepository extends JpaRepository<UtilityBill, Long> {
    interface UtilityRow {
        UtilityBill getBill();

        Property getBuilding();
    }

    String FIELDS = "select b as bill, p as building from UtilityBill b join Property p on p.id = b.propertyId where ";

    @Query(FIELDS + VISIBLE)
    Page<UtilityRow> findVisible(PropertyScope scope, Pageable pageable);

    @Query(FIELDS + "b.id = :id and " + VISIBLE)
    Optional<UtilityRow> findVisible(Long id, PropertyScope scope);
}
