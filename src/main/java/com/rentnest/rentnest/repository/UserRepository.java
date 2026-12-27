package com.rentnest.rentnest.repository;

import com.rentnest.rentnest.entity.User;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {
    Page<User> findByCompanyId(Long companyId, Pageable pageable);

    Optional<User> findByIdAndCompanyId(Long id, Long companyId);

    /** Login and password reset only, where the company is not known yet. */
    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);
}
