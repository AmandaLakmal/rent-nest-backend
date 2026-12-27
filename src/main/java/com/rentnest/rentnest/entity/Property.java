package com.rentnest.rentnest.entity;

import jakarta.persistence.Entity;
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
    private boolean archived;

    public Property(Long companyId) {
        super(companyId);
    }
}
