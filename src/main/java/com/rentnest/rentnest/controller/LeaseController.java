package com.rentnest.rentnest.controller;

import com.rentnest.rentnest.dto.common.PageResponse;
import com.rentnest.rentnest.dto.lease.DeductionRequest;
import com.rentnest.rentnest.dto.lease.DepositReceivedRequest;
import com.rentnest.rentnest.dto.lease.DepositResponse;
import com.rentnest.rentnest.dto.lease.EndingLeaseResponse;
import com.rentnest.rentnest.dto.lease.InspectionRequest;
import com.rentnest.rentnest.dto.lease.InspectionResponse;
import com.rentnest.rentnest.dto.lease.LeaseOptionsResponse;
import com.rentnest.rentnest.dto.lease.LeaseRequest;
import com.rentnest.rentnest.dto.lease.LeaseResponse;
import com.rentnest.rentnest.dto.lease.LeaseSummaryResponse;
import com.rentnest.rentnest.dto.lease.LeaseTerminateRequest;
import com.rentnest.rentnest.dto.lease.RelistRequest;
import com.rentnest.rentnest.entity.enums.LeaseStatus;
import com.rentnest.rentnest.security.StaffOnly;
import com.rentnest.rentnest.service.DeductionService;
import com.rentnest.rentnest.service.InspectionService;
import com.rentnest.rentnest.service.LeaseService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Reading is open to staff and the tenant of the lease. The services limit the records. */
@RestController
@RequestMapping("/api/leases")
@RequiredArgsConstructor
public class LeaseController {
    private final LeaseService leaseService;
    private final InspectionService inspectionService;
    private final DeductionService deductionService;

    @GetMapping
    public PageResponse<LeaseSummaryResponse> list(@RequestParam(required = false) LeaseStatus status,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return leaseService.list(status, page, size);
    }

    @StaffOnly
    @GetMapping("/options")
    public LeaseOptionsResponse options() {
        return leaseService.options();
    }

    @StaffOnly
    @GetMapping("/ending")
    public List<EndingLeaseResponse> ending() {
        return leaseService.ending();
    }

    @StaffOnly
    @PutMapping("/{id}/relist")
    public LeaseResponse relist(@PathVariable Long id, @Valid @RequestBody RelistRequest body) {
        return leaseService.relist(id, body.relist());
    }

    @GetMapping("/{id}")
    public LeaseResponse get(@PathVariable Long id) {
        return leaseService.get(id);
    }

    @StaffOnly
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public LeaseResponse create(@Valid @RequestBody LeaseRequest body) {
        return leaseService.create(body);
    }

    @StaffOnly
    @PutMapping("/{id}")
    public LeaseResponse update(@PathVariable Long id, @Valid @RequestBody LeaseRequest body) {
        return leaseService.update(id, body);
    }

    @StaffOnly
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        leaseService.delete(id);
    }

    @StaffOnly
    @PostMapping("/{id}/activate")
    public LeaseResponse activate(@PathVariable Long id) {
        return leaseService.activate(id);
    }

    @StaffOnly
    @PostMapping("/{id}/terminate")
    public LeaseResponse terminate(@PathVariable Long id, @Valid @RequestBody LeaseTerminateRequest body) {
        return leaseService.terminate(id, body);
    }

    @StaffOnly
    @PostMapping("/{id}/renew")
    @ResponseStatus(HttpStatus.CREATED)
    public LeaseResponse renew(@PathVariable Long id) {
        return leaseService.renew(id);
    }

    @GetMapping("/{id}/inspections")
    public List<InspectionResponse> inspections(@PathVariable Long id) {
        return inspectionService.list(id);
    }

    @StaffOnly
    @PostMapping("/{id}/inspections")
    @ResponseStatus(HttpStatus.CREATED)
    public InspectionResponse createInspection(@PathVariable Long id, @Valid @RequestBody InspectionRequest body) {
        return inspectionService.create(id, body);
    }

    @GetMapping("/{id}/deductions")
    public DepositResponse deductions(@PathVariable Long id) {
        return deductionService.get(id);
    }

    @StaffOnly
    @PutMapping("/{id}/deposit-received")
    public DepositResponse depositReceived(@PathVariable Long id, @Valid @RequestBody DepositReceivedRequest body) {
        return deductionService.markReceived(id, body);
    }

    @StaffOnly
    @DeleteMapping("/{id}/deposit-received")
    public DepositResponse undoDepositReceived(@PathVariable Long id) {
        return deductionService.undoReceived(id);
    }

    /** Sent as a form, because it can include a photo. */
    @StaffOnly
    @PostMapping("/{id}/deductions")
    @ResponseStatus(HttpStatus.CREATED)
    public DepositResponse addDeduction(@PathVariable Long id, @Valid @ModelAttribute DeductionRequest form) {
        return deductionService.add(id, form);
    }
}
