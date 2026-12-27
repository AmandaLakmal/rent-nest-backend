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
@Table(name = "companies")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Company extends BaseEntity {
    private String name;
    private String subdomain;

    public Company(String name, String subdomain) {
        this.name = name;
        this.subdomain = subdomain;
    }
}
