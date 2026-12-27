package com.rentnest.rentnest.repository;

import static com.rentnest.rentnest.security.PropertyScope.VISIBLE;

import com.rentnest.rentnest.entity.Property;
import com.rentnest.rentnest.security.PropertyScope;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface PropertyRepository extends JpaRepository<Property, Long> {
    @Query("select p from Property p where p.archived = false and " + VISIBLE)
    Page<Property> findVisible(PropertyScope scope, Pageable pageable);

    @Query("select p from Property p where p.id = :id and p.archived = false and " + VISIBLE)
    Optional<Property> findVisible(Long id, PropertyScope scope);

    /** Use only for a record that was already checked. */
    Optional<Property> findByIdAndCompanyId(Long id, Long companyId);
}
