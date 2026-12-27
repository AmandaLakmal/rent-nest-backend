package com.rentnest.rentnest.service;

import com.rentnest.rentnest.dto.common.PageResponse;
import com.rentnest.rentnest.dto.payment.CheckoutResponse;
import com.rentnest.rentnest.dto.payment.OnlinePaymentRequest;
import com.rentnest.rentnest.dto.payment.PaymentDetailResponse;
import com.rentnest.rentnest.dto.payment.RejectRequest;
import com.rentnest.rentnest.dto.payment.SlipRequest;
import com.rentnest.rentnest.entity.enums.PaymentStatus;
import com.rentnest.rentnest.integration.payhere.PayHereNotice;

public interface PaymentService {
    PageResponse<PaymentDetailResponse> list(PaymentStatus status, int page, int size);

    PaymentDetailResponse get(Long id);

    PaymentDetailResponse sendSlip(Long invoiceId, SlipRequest request);

    CheckoutResponse startOnline(Long invoiceId, OnlinePaymentRequest request);

    PaymentDetailResponse confirm(Long id);

    PaymentDetailResponse reject(Long id, RejectRequest request);

    /** A notice from PayHere. Nothing in it is trusted before its signature is checked. */
    void receiveNotice(PayHereNotice notice);
}
