package com.rentnest.rentnest.service.impl;

import com.rentnest.rentnest.entity.UserTour;
import com.rentnest.rentnest.repository.UserTourRepository;
import com.rentnest.rentnest.security.CurrentUser;
import com.rentnest.rentnest.security.CurrentUserProvider;
import com.rentnest.rentnest.service.TourService;
import java.time.Clock;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class TourServiceImpl implements TourService {
    private final UserTourRepository tourRepository;
    private final CurrentUserProvider currentUser;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public List<String> seen() {
        CurrentUser user = currentUser.get();
        return tourRepository.findByCompanyIdAndUserId(user.companyId(), user.id()).stream()
                .map(UserTour::getTourKey).toList();
    }

    @Override
    @Transactional
    public void markSeen(String tourKey) {
        CurrentUser user = currentUser.get();
        if (!tourRepository.existsByCompanyIdAndUserIdAndTourKey(user.companyId(), user.id(), tourKey)) {
            tourRepository.save(new UserTour(user.companyId(), user.id(), tourKey, clock.instant()));
        }
    }
}
