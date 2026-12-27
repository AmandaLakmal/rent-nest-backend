package com.rentnest.rentnest.service;

import com.rentnest.rentnest.dto.property.PhotoResponse;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

/** Uploaded files and who may open them. */
public interface FileService {
    record FileContent(Resource resource, String contentType) {
    }

    /**
     * Stores a photo, then runs {@code save} with the new file ID in the same transaction. If that fails, the photo is
     * removed again. Check permission before calling this.
     */
    <T> T savePhoto(MultipartFile file, Function<Long, T> save);

    /** The same as {@link #savePhoto}, but a bank slip can also be a PDF. */
    <T> T saveSlip(MultipartFile file, Function<Long, T> save);

    /** Runs {@code remove} in a transaction, then deletes the files whose IDs it returns. */
    void deleteFiles(Supplier<List<Long>> remove);

    PhotoResponse addUnitPhoto(Long unitId, MultipartFile file);

    void deleteUnitPhoto(Long unitId, Long photoId);

    /** For logged-in users, after a permission check. */
    FileContent open(Long fileId);

    /** For visitors: photos of available units only. */
    FileContent openPublicPhoto(Long unitId, Long photoId);
}
