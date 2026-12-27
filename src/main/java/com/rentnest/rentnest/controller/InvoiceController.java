package com.rentnest.rentnest.controller;

import com.rentnest.rentnest.dto.common.PageResponse;
import com.rentnest.rentnest.dto.payment.CheckoutResponse;
import com.rentnest.rentnest.dto.payment.InvoiceFilter;
import com.rentnest.rentnest.dto.payment.InvoiceResponse;
import com.rentnest.rentnest.dto.payment.InvoiceSummaryResponse;
import com.rentnest.rentnest.dto.payment.OnlinePaymentRequest;
import com.rentnest.rentnest.dto.payment.OwedResponse;
import com.rentnest.rentnest.dto.payment.PaymentDetailResponse;
import com.rentnest.rentnest.dto.payment.SlipRequest;
import com.rentnest.rentnest.service.InvoiceService;
import com.rentnest.rentnest.service.PaymentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Staff see the bills of their properties. Tenants see and pay their own. */
@RestController
@RequestMapping("/api/invoices")
@RequiredArgsConstructor
public class InvoiceController {
    private final InvoiceService invoiceService;
    private final PaymentService paymentService;

    @GetMapping
    public PageResponse<InvoiceSummaryResponse> list(@RequestParam(required = false) InvoiceFilter filter,
            @RequestParam(required = false) Long leaseId, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return invoiceService.list(filter, leaseId, page, size);
    }

    @GetMapping("/summary")
    public OwedResponse summary() {
        return invoiceService.owed();
    }

    @GetMapping("/{id}")
    public InvoiceResponse get(@PathVariable Long id) {
        return invoiceService.get(id);
    }

    /** Sent as a form, because it includes the slip. */
    @PreAuthorize("hasRole('TENANT')")
    @PostMapping("/{id}/payments/slip")
    @ResponseStatus(HttpStatus.CREATED)
    public PaymentDetailResponse sendSlip(@PathVariable Long id, @Valid @ModelAttribute SlipRequest form) {
        return paymentService.sendSlip(id, form);
    }

    @PreAuthorize("hasRole('TENANT')")
    @PostMapping("/{id}/payments/online")
    @ResponseStatus(HttpStatus.CREATED)
    public CheckoutResponse startOnline(@PathVariable Long id, @Valid @RequestBody OnlinePaymentRequest body) {
        return paymentService.startOnline(id, body);
    }
}
