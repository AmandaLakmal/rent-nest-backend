package com.rentnest.rentnest.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "companies")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Company extends BaseEntity {
    private String name;
    private String subdomain;

    /** Empty while the company is on. The system owner sets it. */
    private Instant switchedOffAt;

    public Company(String name, String subdomain) {
        this.name = name;
        this.subdomain = subdomain;
    }

    public boolean isOn() {
        return switchedOffAt == null;
    }
}
