package com.rentnest.rentnest.repository;

import static com.rentnest.rentnest.security.PropertyScope.VISIBLE;

import com.rentnest.rentnest.dto.listing.ListingAreaResponse;
import com.rentnest.rentnest.dto.listing.ListingSearch;
import com.rentnest.rentnest.entity.Unit;
import com.rentnest.rentnest.entity.enums.District;
import com.rentnest.rentnest.entity.enums.UnitStatus;
import com.rentnest.rentnest.security.PropertyScope;
import jakarta.persistence.LockModeType;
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

        District getDistrict();

        String getCompanyName();
    }

    interface VisibleUnit {
        Unit getUnit();

        String getPropertyName();
    }

    interface StatusCount {
        Long getPropertyId();

        UnitStatus getStatus();

        long getTotal();
    }

    String PUBLIC = " from Unit u join Property p on p.id = u.propertyId join Company c on c.id = u.companyId"
            + " where u.status = UnitStatus.AVAILABLE and u.archived = false and p.archived = false"
            + " and c.switchedOffAt is null ";

    /** JPQL conditions for a parameter called {@code search}. */
    String SEARCH = """
             and (:#{#search.district} is null or p.district = :#{#search.district})
             and (:#{#search.area} is null or p.area = :#{#search.area})
             and (:#{#search.type} is null or u.type = :#{#search.type})
             and (:#{#search.minRent} is null or u.monthlyRent >= :#{#search.minRent})
             and (:#{#search.maxRent} is null or u.monthlyRent <= :#{#search.maxRent})
             and (:#{#search.minBedrooms} is null or u.bedrooms >= :#{#search.minBedrooms})
             and (:#{#search.minBathrooms} is null or u.bathrooms >= :#{#search.minBathrooms})
             and (:#{#search.minSize} is null or u.floorArea >= :#{#search.minSize})
             and (:#{#search.maxSize} is null or u.floorArea <= :#{#search.maxSize})
             and (:#{#search.furnished()} = false or u.furnished = true)
             and (:#{#search.parking()} = false or u.parking = true)
             and (:#{#search.airConditioning()} = false or u.airConditioning = true)
             and (:#{#search.hotWater()} = false or u.hotWater = true)
             and (:#{#search.petsAllowed()} = false or u.petsAllowed = true)
             and (:#{#search.photos} = false or exists (select 1 from UnitPhoto f where f.unitId = u.id))
            """;

    List<Unit> findByCompanyIdAndPropertyIdAndArchivedFalseOrderByNameAscIdAsc(Long companyId, Long propertyId);

    @Query("select u from Unit u join Property p on p.id = u.propertyId"
            + " where u.id = :id and u.archived = false and p.archived = false and " + VISIBLE)
    Optional<Unit> findVisible(Long id, PropertyScope scope);

    /** Locks the unit, so two changes at the same moment happen one after the other. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from Unit u where u.id = :id and u.companyId = :companyId and u.archived = false")
    Optional<Unit> findForChange(Long id, Long companyId);

    /** Locks the unit even when it is archived, because its old leases still need settling. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from Unit u where u.id = :id and u.companyId = :companyId")
    Optional<Unit> findLocked(Long id, Long companyId);

    /** Scheduled job only, where no user is logged in. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from Unit u where u.id = (select l.unitId from Lease l where l.id = :leaseId)")
    Optional<Unit> findLockedByLease(Long leaseId);

    @Query("select u as unit, p.name as propertyName from Unit u join Property p on p.id = u.propertyId"
            + " where u.archived = false and p.archived = false and " + VISIBLE + " order by p.name, u.name, u.id")
    List<VisibleUnit> findAllVisible(PropertyScope scope);

    @Query("select u.propertyId as propertyId, u.status as status, count(u) as total from Unit u"
            + " where u.companyId = :companyId and u.archived = false and u.propertyId in :propertyIds"
            + " group by u.propertyId, u.status")
    List<StatusCount> countByStatus(Long companyId, Collection<Long> propertyIds);

    @Query("select u as unit, p.area as area, p.district as district, c.name as companyName" + PUBLIC
            + SEARCH)
    Page<PublicUnit> findPublic(ListingSearch search, Pageable pageable);

    @Query("select u as unit, p.area as area, p.district as district, c.name as companyName" + PUBLIC
            + " and u.id = :id")
    Optional<PublicUnit> findPublic(Long id);

    @Query("select distinct new com.rentnest.rentnest.dto.listing.ListingAreaResponse(p.district, p.area)" + PUBLIC
            + " order by p.area, p.district")
    List<ListingAreaResponse> findPublicAreas();

    @Query("select count(u)" + PUBLIC)
    long countPublic();
}
