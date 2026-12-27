package com.rentnest.rentnest.controller;

import com.rentnest.rentnest.dto.property.PhotoResponse;
import com.rentnest.rentnest.dto.property.UnitRequest;
import com.rentnest.rentnest.dto.property.UnitResponse;
import com.rentnest.rentnest.security.StaffOnly;
import com.rentnest.rentnest.service.FileService;
import com.rentnest.rentnest.service.UnitService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@StaffOnly
@RestController
@RequestMapping("/api/units/{id}")
@RequiredArgsConstructor
public class UnitController {
    private final UnitService unitService;
    private final FileService fileService;

    @GetMapping
    public UnitResponse get(@PathVariable Long id) {
        return unitService.get(id);
    }

    @PutMapping
    public UnitResponse update(@PathVariable Long id, @Valid @RequestBody UnitRequest body) {
        return unitService.update(id, body);
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void archive(@PathVariable Long id) {
        unitService.archive(id);
    }

    @PostMapping("/photos")
    @ResponseStatus(HttpStatus.CREATED)
    public PhotoResponse addPhoto(@PathVariable Long id, @RequestParam MultipartFile file) {
        return fileService.addUnitPhoto(id, file);
    }

    @DeleteMapping("/photos/{photoId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePhoto(@PathVariable Long id, @PathVariable Long photoId) {
        fileService.deleteUnitPhoto(id, photoId);
    }
}
