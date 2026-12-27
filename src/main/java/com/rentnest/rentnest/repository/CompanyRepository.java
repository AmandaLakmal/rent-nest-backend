package com.rentnest.rentnest.repository;

import com.rentnest.rentnest.entity.Company;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CompanyRepository extends JpaRepository<Company, Long> {
    boolean existsBySubdomain(String subdomain);
}
