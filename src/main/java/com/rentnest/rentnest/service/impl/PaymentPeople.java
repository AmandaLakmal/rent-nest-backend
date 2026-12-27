package com.rentnest.rentnest.service.impl;

import com.rentnest.rentnest.dto.payment.PaymentResponse;
import com.rentnest.rentnest.entity.Payment;
import com.rentnest.rentnest.entity.StoredFile;
import com.rentnest.rentnest.entity.User;
import com.rentnest.rentnest.mapper.PaymentMapper;
import com.rentnest.rentnest.repository.StoredFileRepository;
import com.rentnest.rentnest.repository.UserRepository;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Adds the reviewer's name and the type of the slip to payments that were already checked. */
@Component
@RequiredArgsConstructor
class PaymentPeople {
    private final UserRepository userRepository;
    private final StoredFileRepository fileRepository;
    private final PaymentMapper paymentMapper;

    List<PaymentResponse> toResponses(Long companyId, List<Payment> payments) {
        Map<Long, String> names = userRepository.findByCompanyIdAndIdIn(companyId,
                payments.stream().map(Payment::getReviewedBy).filter(Objects::nonNull).collect(Collectors.toSet()))
                .stream().collect(Collectors.toMap(User::getId, User::getFullName));
        Map<Long, String> types = fileRepository.findByCompanyIdAndIdIn(companyId,
                payments.stream().map(Payment::getSlipFileId).filter(Objects::nonNull).toList())
                .stream().collect(Collectors.toMap(StoredFile::getId, StoredFile::getContentType));
        return payments.stream().map(p -> paymentMapper.toPayment(p,
                p.getReviewedBy() == null ? null : names.get(p.getReviewedBy()),
                p.getSlipFileId() == null ? null : types.get(p.getSlipFileId()))).toList();
    }
}
