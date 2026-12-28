package com.rentnest.rentnest.entity;

import com.rentnest.rentnest.entity.enums.District;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "properties")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Property extends CompanyEntity {
    private Long landlordId;
    private String name;
    private String address;
    private String area;

    /** Empty only for a property added before districts, until somebody edits it. */
    @Enumerated(EnumType.STRING)
    private District district;

    private boolean archived;

    public Property(Long companyId) {
        super(companyId);
    }
}
