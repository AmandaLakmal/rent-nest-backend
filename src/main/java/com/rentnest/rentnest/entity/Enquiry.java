package com.rentnest.rentnest.entity;

import com.rentnest.rentnest.entity.enums.EnquiryStatus;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Entity
@Table(name = "enquiries")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Enquiry extends CompanyEntity {
    private Long unitId;
    private String name;
    private String phone;
    private String email;
    private String message;

    @Setter
    @Enumerated(EnumType.STRING)
    private EnquiryStatus status = EnquiryStatus.NEW;

    /** The company comes from the unit, because the visitor is not logged in. */
    public Enquiry(Unit unit, String name, String phone, String email, String message) {
        super(unit.getCompanyId());
        this.unitId = unit.getId();
        this.name = name;
        this.phone = phone;
        this.email = email;
        this.message = message;
    }
}
