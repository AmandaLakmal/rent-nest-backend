package com.rentnest.rentnest.service;

import com.rentnest.rentnest.dto.common.PageResponse;
import com.rentnest.rentnest.dto.property.PhotoResponse;
import com.rentnest.rentnest.dto.repair.RepairAssignRequest;
import com.rentnest.rentnest.dto.repair.RepairFilter;
import com.rentnest.rentnest.dto.repair.RepairOptionsResponse;
import com.rentnest.rentnest.dto.repair.RepairRequest;
import com.rentnest.rentnest.dto.repair.RepairResponse;
import com.rentnest.rentnest.dto.repair.RepairStatusRequest;
import com.rentnest.rentnest.dto.repair.RepairSummaryResponse;
import com.rentnest.rentnest.dto.repair.RepairUpdateRequest;
import org.springframework.web.multipart.MultipartFile;

public interface MaintenanceService {
    PageResponse<RepairSummaryResponse> list(RepairFilter filter, int page, int size);

    RepairResponse get(Long id);

    RepairOptionsResponse options();

    RepairResponse report(RepairRequest request);

    RepairResponse assign(Long id, RepairAssignRequest request);

    RepairResponse changeStatus(Long id, RepairStatusRequest request);

    RepairResponse update(Long id, RepairUpdateRequest request);

    PhotoResponse addPhoto(Long id, MultipartFile file);
}
