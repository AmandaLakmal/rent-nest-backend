package com.rentnest.rentnest.repository;

import static com.rentnest.rentnest.security.PropertyScope.VISIBLE;

import com.rentnest.rentnest.entity.Unit;
import com.rentnest.rentnest.entity.enums.UnitStatus;
import com.rentnest.rentnest.entity.enums.UnitType;
import com.rentnest.rentnest.security.PropertyScope;
import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface UnitRepository extends JpaRepository<Unit, Long> {
    /** An available unit with the only parts of its property that the public may see. */
    interface PublicUnit {
        Unit getUnit();

        String getArea();

        String getCompanyName();
    }

    interface StatusCount {
        Long getPropertyId();

        UnitStatus getStatus();

        long getTotal();
    }

    String PUBLIC = " from Unit u join Property p on p.id = u.propertyId join Company c on c.id = u.companyId"
            + " where u.status = UnitStatus.AVAILABLE and u.archived = false and p.archived = false ";

    List<Unit> findByCompanyIdAndPropertyIdAndArchivedFalseOrderByNameAscIdAsc(Long companyId, Long propertyId);

    @Query("select u from Unit u join Property p on p.id = u.propertyId"
            + " where u.id = :id and u.archived = false and p.archived = false and " + VISIBLE)
    Optional<Unit> findVisible(Long id, PropertyScope scope);

    /** Locks the unit, so two changes at the same moment happen one after the other. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from Unit u where u.id = :id and u.companyId = :companyId and u.archived = false")
    Optional<Unit> findForChange(Long id, Long companyId);

    @Query("select u.propertyId as propertyId, u.status as status, count(u) as total from Unit u"
            + " where u.companyId = :companyId and u.archived = false and u.propertyId in :propertyIds"
            + " group by u.propertyId, u.status")
    List<StatusCount> countByStatus(Long companyId, Collection<Long> propertyIds);

    @Query("select u as unit, p.area as area, c.name as companyName" + PUBLIC
            + " and (:area is null or p.area = :area) and (:type is null or u.type = :type)"
            + " and (:maxRent is null or u.monthlyRent <= :maxRent)")
    Page<PublicUnit> findPublic(String area, UnitType type, BigDecimal maxRent, Pageable pageable);

    @Query("select u as unit, p.area as area, c.name as companyName" + PUBLIC + " and u.id = :id")
    Optional<PublicUnit> findPublic(Long id);

    @Query("select distinct p.area" + PUBLIC + " order by p.area")
    List<String> findPublicAreas();
}
