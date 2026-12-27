package com.rentnest.rentnest.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "files")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StoredFile extends CompanyEntity {
    private String storageKey;
    private String originalName;
    private String contentType;
    private long size;
    private Long uploadedBy;

    public StoredFile(Long companyId, Long uploadedBy, String storageKey, String originalName, String contentType,
            long size) {
        super(companyId);
        this.uploadedBy = uploadedBy;
        this.storageKey = storageKey;
        this.originalName = originalName;
        this.contentType = contentType;
        this.size = size;
    }
}
