package com.rentnest.rentnest.repository;

import com.rentnest.rentnest.entity.UserTour;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserTourRepository extends JpaRepository<UserTour, Long> {
    List<UserTour> findByCompanyIdAndUserId(Long companyId, Long userId);

    boolean existsByCompanyIdAndUserIdAndTourKey(Long companyId, Long userId, String tourKey);
}
