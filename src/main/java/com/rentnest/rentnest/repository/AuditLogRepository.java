package com.rentnest.rentnest.repository;

import com.rentnest.rentnest.entity.AuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/** Has no update or delete on purpose. */
public interface AuditLogRepository extends Repository<AuditLog, Long> {
    interface AuditRow {
        AuditLog getEntry();

        String getUserName();
    }

    AuditLog save(AuditLog entry);

    /** @param landlordId only entries of this landlord's properties, or null for the whole company */
    @Query("select a as entry, u.fullName as userName from AuditLog a join User u on u.id = a.userId"
            + " where a.companyId = :companyId and (:landlordId is null or exists ("
            + "   select 1 from Property p where p.id = a.propertyId and p.landlordId = :landlordId))")
    Page<AuditRow> search(Long companyId, Long landlordId, Pageable pageable);
}
