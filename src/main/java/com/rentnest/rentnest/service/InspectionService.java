package com.rentnest.rentnest.service;

import com.rentnest.rentnest.dto.lease.AcknowledgeRequest;
import com.rentnest.rentnest.dto.lease.InspectionRequest;
import com.rentnest.rentnest.dto.lease.InspectionResponse;
import com.rentnest.rentnest.dto.property.PhotoResponse;
import java.util.List;
import org.springframework.web.multipart.MultipartFile;

/** Move-in and move-out condition records. */
public interface InspectionService {
    List<InspectionResponse> list(Long leaseId);

    InspectionResponse create(Long leaseId, InspectionRequest request);

    InspectionResponse update(Long id, InspectionRequest request);

    PhotoResponse addPhoto(Long id, Long itemId, MultipartFile file);

    void deletePhoto(Long id, Long photoId);

    InspectionResponse acknowledge(Long id, AcknowledgeRequest request);
}
