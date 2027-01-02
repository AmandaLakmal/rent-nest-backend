package com.rentnest.rentnest.repository;

import com.rentnest.rentnest.entity.Company;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface CompanyRepository extends JpaRepository<Company, Long> {
    /** JPQL condition for scheduled jobs, for a record called {@code l}. */
    String ON = " and l.companyId in (select c.id from Company c where c.switchedOffAt is null) ";

    /** Every company except the internal one of the system owner. */
    String REAL = " from Company c where c.subdomain <> 'admin' ";

    String UNITS = "(select count(u) from Unit u join Property p on p.id = u.propertyId"
            + " where u.companyId = c.id and u.archived = false and p.archived = false";

    /** For the system owner. It holds counts only. Never add anything about a person, a lease or a payment. */
    interface CompanyCounts {
        Company getCompany();

        long getUsers();

        long getUnits();

        long getAvailable();
    }

    boolean existsBySubdomain(String subdomain);

    /** @param start small letters, numbers and hyphens only */
    @Query("select c.subdomain from Company c where c.subdomain like concat(:start, '%')")
    Set<String> findSubdomainsStartingWith(String start);

    Optional<Company> findBySubdomain(String subdomain);

    @Query(value = "select c as company, (select count(x) from User x where x.companyId = c.id) as users, "
            + UNITS + ") as units, " + UNITS + " and u.status = UnitStatus.AVAILABLE) as available" + REAL,
            countQuery = "select count(c)" + REAL)
    Page<CompanyCounts> findCounts(Pageable pageable);

    @Query("select c" + REAL + "and c.id = :id")
    Optional<Company> findReal(Long id);

    @Query("select count(c)" + REAL)
    long countReal();

    @Query("select count(c)" + REAL + "and c.switchedOffAt is not null")
    long countSwitchedOff();

    @Query("select count(u) from Unit u join Property p on p.id = u.propertyId"
            + " where u.archived = false and p.archived = false")
    long countUnits();
}
