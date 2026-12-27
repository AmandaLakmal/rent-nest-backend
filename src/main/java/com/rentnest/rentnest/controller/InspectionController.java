package com.rentnest.rentnest.controller;

import com.rentnest.rentnest.dto.lease.AcknowledgeRequest;
import com.rentnest.rentnest.dto.lease.InspectionRequest;
import com.rentnest.rentnest.dto.lease.InspectionResponse;
import com.rentnest.rentnest.dto.property.PhotoResponse;
import com.rentnest.rentnest.security.StaffOnly;
import com.rentnest.rentnest.service.InspectionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/inspections/{id}")
@RequiredArgsConstructor
public class InspectionController {
    private final InspectionService inspectionService;

    @StaffOnly
    @PutMapping
    public InspectionResponse update(@PathVariable Long id, @Valid @RequestBody InspectionRequest body) {
        return inspectionService.update(id, body);
    }

    @StaffOnly
    @PostMapping("/photos")
    @ResponseStatus(HttpStatus.CREATED)
    public PhotoResponse addPhoto(@PathVariable Long id, @RequestParam Long itemId, @RequestParam MultipartFile file) {
        return inspectionService.addPhoto(id, itemId, file);
    }

    @StaffOnly
    @DeleteMapping("/photos/{photoId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePhoto(@PathVariable Long id, @PathVariable Long photoId) {
        inspectionService.deletePhoto(id, photoId);
    }

    @PreAuthorize("hasRole('TENANT')")
    @PostMapping("/acknowledge")
    public InspectionResponse acknowledge(@PathVariable Long id, @Valid @RequestBody AcknowledgeRequest body) {
        return inspectionService.acknowledge(id, body);
    }
}
