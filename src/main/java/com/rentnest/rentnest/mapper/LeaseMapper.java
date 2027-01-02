package com.rentnest.rentnest.mapper;

import com.rentnest.rentnest.dto.lease.DepositResponse;
import com.rentnest.rentnest.dto.lease.EndingLeaseResponse;
import com.rentnest.rentnest.dto.lease.InspectionResponse;
import com.rentnest.rentnest.dto.lease.LeaseOptionsResponse.UnitOption;
import com.rentnest.rentnest.dto.lease.LeaseResponse;
import com.rentnest.rentnest.dto.lease.LeaseSummaryResponse;
import com.rentnest.rentnest.dto.property.PhotoResponse;
import com.rentnest.rentnest.entity.DepositDeduction;
import com.rentnest.rentnest.entity.Inspection;
import com.rentnest.rentnest.entity.InspectionItem;
import com.rentnest.rentnest.entity.InspectionPhoto;
import com.rentnest.rentnest.entity.Lease;
import com.rentnest.rentnest.entity.Property;
import com.rentnest.rentnest.entity.Unit;
import com.rentnest.rentnest.entity.User;
import com.rentnest.rentnest.repository.LeaseRepository.LeaseRow;
import com.rentnest.rentnest.repository.UnitRepository.VisibleUnit;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class LeaseMapper {
    public LeaseSummaryResponse toSummary(LeaseRow row) {
        Lease lease = row.getLease();
        return new LeaseSummaryResponse(lease.getId(), lease.getStatus(), row.getUnit().getName(),
                row.getBuilding().getName(), row.getTenant().getFullName(), lease.getStartDate(), lease.getEndDate(),
                lease.getRent(), lease.getTerminationReason() != null);
    }

    public LeaseResponse toResponse(LeaseRow row, List<String> clauses, Lease next, boolean started) {
        Lease lease = row.getLease();
        Unit unit = row.getUnit();
        Property property = row.getBuilding();
        User tenant = row.getTenant();
        return new LeaseResponse(lease.getId(), lease.getStatus(), started, unit.getId(), unit.getName(),
                property.getId(), property.getName(), property.getAddress(),
                new LeaseResponse.Tenant(tenant.getId(), tenant.getFullName(), tenant.getEmail(), tenant.getPhone()),
                lease.getStartDate(), lease.getEndDate(), lease.getRent(), lease.getDeposit(), lease.getDueDay(),
                lease.getLateFee(), lease.getLateGraceDays(), lease.getOccupants(), clauses,
                lease.getTerminationReason(), lease.getRenewedFromId(), next == null ? null : next.getId(),
                next == null ? null : next.getStatus(), lease.isRelist());
    }

    public EndingLeaseResponse toEnding(LeaseRow row, LocalDate today) {
        LocalDate end = row.getLease().getEndDate();
        return new EndingLeaseResponse(row.getLease().getId(), row.getTenant().getFullName(), row.getUnit().getName(),
                row.getBuilding().getName(), end, ChronoUnit.DAYS.between(today, end));
    }

    public UnitOption toOption(VisibleUnit found) {
        Unit unit = found.getUnit();
        return new UnitOption(unit.getId(), unit.getName(), found.getPropertyName(), unit.getMonthlyRent(),
                unit.getStatus());
    }

    public PhotoResponse toPhoto(InspectionPhoto photo) {
        return new PhotoResponse(photo.getId(), url(photo.getFileId()));
    }

    public InspectionResponse toInspection(Inspection inspection, List<InspectionItem> items,
            List<InspectionPhoto> photos) {
        return new InspectionResponse(inspection.getId(), inspection.getLeaseId(), inspection.getType(),
                inspection.getCreatedAt(), inspection.getAcknowledgedAt(), inspection.getTenantComment(),
                items.stream().map(item -> new InspectionResponse.Room(item.getId(), item.getRoom(),
                        item.getConditionNote(), photos.stream().filter(p -> p.getItemId().equals(item.getId()))
                                .map(this::toPhoto).toList())).toList());
    }

    public DepositResponse toDeposit(Lease lease, List<DepositDeduction> items, BigDecimal deducted,
            Map<Long, String> names) {
        return new DepositResponse(lease.getDeposit(), lease.getDepositReceivedOn(), lease.getDepositMethod(), deducted,
                lease.getDeposit().subtract(deducted),
                items.stream().map(d -> new DepositResponse.Item(d.getId(), d.getAmount(), d.getReason(),
                        d.getFileId() == null ? null : url(d.getFileId()), names.get(d.getCreatedBy()),
                        d.getCreatedAt())).toList());
    }

    private static String url(Long fileId) {
        return "/api/files/" + fileId;
    }
}
