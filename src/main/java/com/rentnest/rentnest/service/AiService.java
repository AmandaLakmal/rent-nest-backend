package com.rentnest.rentnest.service;

import com.rentnest.rentnest.dto.ai.LeaseAnswerResponse;
import com.rentnest.rentnest.dto.ai.LeaseQuestionRequest;
import com.rentnest.rentnest.dto.repair.RepairResponse;

public interface AiService {
    boolean isReady();

    /** Asks for a suggestion once. Later calls return the same one. */
    RepairResponse suggestRepair(Long repairId);

    /** For the tenant of the lease. */
    LeaseAnswerResponse askAboutLease(LeaseQuestionRequest request);
}
