package com.rentnest.rentnest.controller;

import com.rentnest.rentnest.dto.common.PageResponse;
import com.rentnest.rentnest.dto.payment.PaymentDetailResponse;
import com.rentnest.rentnest.dto.payment.RejectRequest;
import com.rentnest.rentnest.entity.enums.PaymentStatus;
import com.rentnest.rentnest.integration.payhere.PayHereNotice;
import com.rentnest.rentnest.security.StaffOnly;
import com.rentnest.rentnest.service.PaymentService;
import jakarta.validation.Valid;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class PaymentController {
    private final PaymentService paymentService;

    @GetMapping("/payments")
    public PageResponse<PaymentDetailResponse> list(@RequestParam(required = false) PaymentStatus status,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return paymentService.list(status, page, size);
    }

    @GetMapping("/payments/{id}")
    public PaymentDetailResponse get(@PathVariable Long id) {
        return paymentService.get(id);
    }

    @StaffOnly
    @PostMapping("/payments/{id}/confirm")
    public PaymentDetailResponse confirm(@PathVariable Long id) {
        return paymentService.confirm(id);
    }

    @StaffOnly
    @PostMapping("/payments/{id}/reject")
    public PaymentDetailResponse reject(@PathVariable Long id, @Valid @RequestBody RejectRequest body) {
        return paymentService.reject(id, body);
    }

    /** Called by PayHere, not by a browser. It has no login and no CSRF token, so its signature is checked. */
    @PostMapping("/public/payments/payhere/notify")
    public void notify(@RequestParam Map<String, String> form) {
        paymentService.receiveNotice(PayHereNotice.of(form));
    }
}
