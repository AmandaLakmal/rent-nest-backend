package com.rentnest.rentnest.service;

import com.rentnest.rentnest.dto.property.PhotoResponse;
import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

/** Uploaded files and who may open them. */
public interface FileService {
    record FileContent(Resource resource, String contentType) {
    }

    PhotoResponse addUnitPhoto(Long unitId, MultipartFile file);

    void deleteUnitPhoto(Long unitId, Long photoId);

    /** For logged-in users, after a permission check. */
    FileContent open(Long fileId);

    /** For visitors: photos of available units only. */
    FileContent openPublicPhoto(Long unitId, Long photoId);
}
