package com.rentnest.rentnest.repository;

import com.rentnest.rentnest.entity.StoredFile;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StoredFileRepository extends JpaRepository<StoredFile, Long> {
    Optional<StoredFile> findByIdAndCompanyId(Long id, Long companyId);

    List<StoredFile> findByCompanyIdAndIdIn(Long companyId, Collection<Long> ids);
}
