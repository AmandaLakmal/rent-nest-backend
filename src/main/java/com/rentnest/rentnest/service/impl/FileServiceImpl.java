package com.rentnest.rentnest.service.impl;

import com.rentnest.rentnest.config.AppProperties;
import com.rentnest.rentnest.dto.property.PhotoResponse;
import com.rentnest.rentnest.entity.StoredFile;
import com.rentnest.rentnest.entity.Unit;
import com.rentnest.rentnest.entity.UnitPhoto;
import com.rentnest.rentnest.exception.BusinessRuleException;
import com.rentnest.rentnest.exception.InvalidFieldException;
import com.rentnest.rentnest.exception.NotFoundException;
import com.rentnest.rentnest.integration.storage.FileStorage;
import com.rentnest.rentnest.integration.storage.PhotoCleaner;
import com.rentnest.rentnest.mapper.PropertyMapper;
import com.rentnest.rentnest.repository.LeaseRepository;
import com.rentnest.rentnest.repository.MaintenanceRequestRepository;
import com.rentnest.rentnest.repository.StoredFileRepository;
import com.rentnest.rentnest.repository.UnitPhotoRepository;
import com.rentnest.rentnest.repository.UnitRepository;
import com.rentnest.rentnest.security.CurrentUser;
import com.rentnest.rentnest.security.CurrentUserProvider;
import com.rentnest.rentnest.security.PropertyScope;
import com.rentnest.rentnest.security.RateLimiter;
import com.rentnest.rentnest.service.FileService;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

/** Uses short transactions, because saving a file must not keep the database waiting. */
@Service
@RequiredArgsConstructor
public class FileServiceImpl implements FileService {
    private static final int MAX_PHOTOS = 10;
    private static final int UPLOADS_PER_USER = 100;
    private static final int MAX_NAME = 200;
    private static final String JPEG = "image/jpeg";
    private static final String PDF = "application/pdf";
    private static final byte[] PDF_START = "%PDF-".getBytes(StandardCharsets.US_ASCII);

    private final StoredFileRepository fileRepository;
    private final UnitPhotoRepository photoRepository;
    private final UnitRepository unitRepository;
    private final LeaseRepository leaseRepository;
    private final MaintenanceRequestRepository repairRepository;
    private final FileStorage storage;
    private final PhotoCleaner photoCleaner;
    private final CurrentUserProvider currentUser;
    private final RateLimiter rateLimiter;
    private final AppProperties properties;
    private final PropertyMapper propertyMapper;
    private final TransactionTemplate transaction;

    @Override
    public <T> T savePhoto(MultipartFile file, Function<Long, T> save) {
        checkLimits();
        return store(file, photoCleaner.clean(bytes(file)), JPEG, save);
    }

    /** Checked before the picture is opened, because that takes the most work. */
    private void checkLimits() {
        CurrentUser user = currentUser.get();
        rateLimiter.check("upload|" + user.id(), UPLOADS_PER_USER);
        if (fileRepository.bytesOf(user.companyId()) >= properties.companyStorageMb() * 1024 * 1024) {
            throw new BusinessRuleException("Your company has used all of its space for files. Remove old photos first");
        }
    }

    @Override
    public <T> T saveSlip(MultipartFile file, Function<Long, T> save) {
        checkLimits();
        byte[] content = bytes(file);
        // Checked by content, because a file name proves nothing.
        if (Arrays.equals(content, 0, Math.min(PDF_START.length, content.length), PDF_START, 0, PDF_START.length)) {
            return store(file, content, PDF, save);
        }
        return store(file, photoCleaner.clean(content), JPEG, save);
    }

    private <T> T store(MultipartFile file, byte[] content, String type, Function<Long, T> save) {
        CurrentUser user = currentUser.get();
        String key = UUID.randomUUID() + (type.equals(PDF) ? ".pdf" : ".jpg");
        storage.save(key, content);
        try {
            return transaction.execute(status -> save.apply(fileRepository.save(new StoredFile(user.companyId(),
                    user.id(), key, name(file), type, content.length)).getId()));
        } catch (RuntimeException e) {
            storage.delete(key);
            throw e;
        }
    }

    @Override
    public void deleteFiles(Supplier<List<Long>> remove) {
        Long companyId = currentUser.get().companyId();
        List<String> keys = transaction.execute(status -> remove.get().stream().map(id -> {
            StoredFile file = fileRepository.findByIdAndCompanyId(id, companyId).orElseThrow();
            fileRepository.delete(file);
            return file.getStorageKey();
        }).toList());
        keys.forEach(storage::delete);
    }

    @Override
    public PhotoResponse addUnitPhoto(Long unitId, MultipartFile file) {
        findUnit(unitId, currentUser.get());
        return savePhoto(file, fileId -> {
            // The lock keeps the limit correct when several photos arrive together.
            Unit unit = unitRepository.findForChange(unitId, currentUser.get().companyId())
                    .orElseThrow(FileServiceImpl::unitNotFound);
            List<UnitPhoto> photos = photoRepository.findByUnitIdInOrderBySortOrderAscIdAsc(List.of(unitId));
            if (photos.size() >= MAX_PHOTOS) {
                throw new BusinessRuleException("A unit can have 10 photos. Remove one first");
            }
            int order = photos.isEmpty() ? 0 : photos.get(photos.size() - 1).getSortOrder() + 1;
            return propertyMapper.toPhoto(photoRepository.save(new UnitPhoto(unit, fileId, order)));
        });
    }

    @Override
    public void deleteUnitPhoto(Long unitId, Long photoId) {
        deleteFiles(() -> {
            findUnit(unitId, currentUser.get());
            UnitPhoto photo = photoRepository.findByIdAndUnitId(photoId, unitId)
                    .orElseThrow(FileServiceImpl::fileNotFound);
            photoRepository.delete(photo);
            photoRepository.flush();
            return List.of(photo.getFileId());
        });
    }

    @Override
    public FileContent open(Long fileId) {
        CurrentUser user = currentUser.get();
        PropertyScope scope = PropertyScope.of(user);
        // Every kind of file has its own check here. A file with no rule stays closed.
        boolean allowed = photoRepository.findByFileIdAndCompanyId(fileId, user.companyId())
                .map(photo -> unitRepository.findVisible(photo.getUnitId(), scope).isPresent())
                .orElseGet(() -> leaseRepository.ownsFile(fileId, scope) || repairRepository.ownsFile(fileId, scope));
        if (!allowed) {
            throw fileNotFound();
        }
        return content(fileId, user.companyId());
    }

    @Override
    public FileContent openPublicPhoto(Long unitId, Long photoId) {
        return unitRepository.findPublic(unitId)
                .flatMap(unit -> photoRepository.findByIdAndUnitId(photoId, unitId))
                .map(photo -> content(photo.getFileId(), photo.getCompanyId()))
                .orElseThrow(FileServiceImpl::fileNotFound);
    }

    private FileContent content(Long fileId, Long companyId) {
        StoredFile file = fileRepository.findByIdAndCompanyId(fileId, companyId).orElseThrow();
        Resource resource = storage.open(file.getStorageKey());
        if (!resource.exists()) {
            throw fileNotFound();
        }
        return new FileContent(resource, file.getContentType());
    }

    private Unit findUnit(Long id, CurrentUser user) {
        return unitRepository.findVisible(id, PropertyScope.of(user)).orElseThrow(FileServiceImpl::unitNotFound);
    }

    private static byte[] bytes(MultipartFile file) {
        if (file.isEmpty()) {
            throw new InvalidFieldException("file", "Choose a JPG or PNG photo");
        }
        try {
            return file.getBytes();
        } catch (IOException e) {
            throw new InvalidFieldException("file", "The photo did not arrive complete. Try again");
        }
    }

    private static String name(MultipartFile file) {
        String name = file.getOriginalFilename();
        if (name == null || name.isBlank()) {
            return "photo";
        }
        return name.length() > MAX_NAME ? name.substring(0, MAX_NAME) : name;
    }

    private static NotFoundException unitNotFound() {
        return new NotFoundException("Unit not found");
    }

    private static NotFoundException fileNotFound() {
        return new NotFoundException("File not found");
    }
}
