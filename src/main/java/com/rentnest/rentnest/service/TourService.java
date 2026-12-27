package com.rentnest.rentnest.service;

import java.util.List;

/** Remembers which guided tours a user has seen. */
public interface TourService {
    List<String> seen();

    void markSeen(String tourKey);
}
