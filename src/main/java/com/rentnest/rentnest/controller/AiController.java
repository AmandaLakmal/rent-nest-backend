package com.rentnest.rentnest.controller;

import com.rentnest.rentnest.dto.ai.AiStatusResponse;
import com.rentnest.rentnest.dto.ai.LeaseAnswerResponse;
import com.rentnest.rentnest.dto.ai.LeaseQuestionRequest;
import com.rentnest.rentnest.dto.repair.RepairResponse;
import com.rentnest.rentnest.service.AiService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class AiController {
    private final AiService aiService;

    @GetMapping("/status")
    public AiStatusResponse status() {
        return new AiStatusResponse(aiService.isReady());
    }

    @PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'PROPERTY_MANAGER', 'LANDLORD', 'TENANT')")
    @PostMapping("/maintenance/{id}/suggestion")
    public RepairResponse suggest(@PathVariable Long id) {
        return aiService.suggestRepair(id);
    }

    @PreAuthorize("hasRole('TENANT')")
    @PostMapping("/lease-question")
    public LeaseAnswerResponse askAboutLease(@Valid @RequestBody LeaseQuestionRequest body) {
        return aiService.askAboutLease(body);
    }
}
