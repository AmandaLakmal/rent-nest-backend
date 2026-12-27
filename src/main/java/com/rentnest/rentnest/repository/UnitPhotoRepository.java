package com.rentnest.rentnest.repository;

import com.rentnest.rentnest.entity.UnitPhoto;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UnitPhotoRepository extends JpaRepository<UnitPhoto, Long> {
    /** Use only with units that were already checked. */
    List<UnitPhoto> findByUnitIdInOrderBySortOrderAscIdAsc(Collection<Long> unitIds);

    Optional<UnitPhoto> findByIdAndUnitId(Long id, Long unitId);

    Optional<UnitPhoto> findByFileIdAndCompanyId(Long fileId, Long companyId);
}
