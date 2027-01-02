package com.rentnest.rentnest.repository;

import com.rentnest.rentnest.entity.StoredFile;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface StoredFileRepository extends JpaRepository<StoredFile, Long> {
    @Query("select coalesce(sum(f.size), 0) from StoredFile f where f.companyId = :companyId")
    long bytesOf(Long companyId);

    Optional<StoredFile> findByIdAndCompanyId(Long id, Long companyId);

    List<StoredFile> findByCompanyIdAndIdIn(Long companyId, Collection<Long> ids);
}
