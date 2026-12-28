package com.rentnest.rentnest.repository;

import com.rentnest.rentnest.entity.User;
import com.rentnest.rentnest.entity.enums.Role;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface UserRepository extends JpaRepository<User, Long> {
    Page<User> findByCompanyId(Long companyId, Pageable pageable);

    Optional<User> findByIdAndCompanyId(Long id, Long companyId);

    /** A user who may use RentNest now: both the user and the company are switched on. */
    @Query("select u from User u join Company c on c.id = u.companyId where u.id = :id and u.companyId = :companyId"
            + " and u.active = true and c.switchedOffAt is null")
    Optional<User> findWorking(Long id, Long companyId);

    boolean existsByRole(Role role);

    List<User> findByCompanyIdAndIdIn(Long companyId, Collection<Long> ids);

    List<User> findByCompanyIdAndRoleInAndActiveTrueOrderByFullName(Long companyId, Collection<Role> roles);

    /** Login and password reset only, where the company is not known yet. */
    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);
}
