package com.rentnest.rentnest.controller;

import com.rentnest.rentnest.security.StaffOnly;
import com.rentnest.rentnest.service.DeductionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@StaffOnly
@RestController
@RequestMapping("/api/deductions")
@RequiredArgsConstructor
public class DeductionController {
    private final DeductionService deductionService;

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@PathVariable Long id) {
        deductionService.remove(id);
    }
}
