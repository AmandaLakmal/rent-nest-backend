package com.rentnest.rentnest.entity;

import com.rentnest.rentnest.entity.enums.SplitMethod;
import com.rentnest.rentnest.entity.enums.UtilityType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "utility_bills")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UtilityBill extends CompanyEntity {
    private Long propertyId;
    @Enumerated(EnumType.STRING)
    private UtilityType type;
    /** The first day of the month. */
    private LocalDate period;
    private BigDecimal amount;
    @Enumerated(EnumType.STRING)
    private SplitMethod splitMethod;

    public UtilityBill(Property property, UtilityType type, LocalDate period, BigDecimal amount,
            SplitMethod splitMethod) {
        super(property.getCompanyId());
        this.propertyId = property.getId();
        this.type = type;
        this.period = period;
        this.amount = amount;
        this.splitMethod = splitMethod;
    }
}
