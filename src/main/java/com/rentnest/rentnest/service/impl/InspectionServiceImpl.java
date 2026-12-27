package com.rentnest.rentnest.service.impl;

import com.rentnest.rentnest.dto.lease.AcknowledgeRequest;
import com.rentnest.rentnest.dto.lease.InspectionRequest;
import com.rentnest.rentnest.dto.lease.InspectionResponse;
import com.rentnest.rentnest.dto.property.PhotoResponse;
import com.rentnest.rentnest.entity.Inspection;
import com.rentnest.rentnest.entity.InspectionItem;
import com.rentnest.rentnest.entity.InspectionPhoto;
import com.rentnest.rentnest.entity.Lease;
import com.rentnest.rentnest.entity.enums.InspectionType;
import com.rentnest.rentnest.exception.BusinessRuleException;
import com.rentnest.rentnest.exception.ConflictException;
import com.rentnest.rentnest.exception.InvalidFieldException;
import com.rentnest.rentnest.exception.NotFoundException;
import com.rentnest.rentnest.mapper.LeaseMapper;
import com.rentnest.rentnest.repository.InspectionItemRepository;
import com.rentnest.rentnest.repository.InspectionPhotoRepository;
import com.rentnest.rentnest.repository.InspectionRepository;
import com.rentnest.rentnest.repository.LeaseRepository;
import com.rentnest.rentnest.security.CurrentUser;
import com.rentnest.rentnest.security.CurrentUserProvider;
import com.rentnest.rentnest.service.FileService;
import com.rentnest.rentnest.service.InspectionService;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
public class InspectionServiceImpl implements InspectionService {
    private static final int MAX_PHOTOS = 10;

    private final InspectionRepository inspectionRepository;
    private final InspectionItemRepository itemRepository;
    private final InspectionPhotoRepository photoRepository;
    private final LeaseRepository leaseRepository;
    private final LeaseFinder leaseFinder;
    private final FileService fileService;
    private final LeaseMapper leaseMapper;
    private final CurrentUserProvider currentUser;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public List<InspectionResponse> list(Long leaseId) {
        Lease lease = leaseFinder.readable(leaseId).getLease();
        return Stream.of(moveIn(lease), own(lease, InspectionType.MOVE_OUT)).flatMap(Optional::stream)
                .map(this::toResponse).toList();
    }

    @Override
    @Transactional
    public InspectionResponse create(Long leaseId, InspectionRequest request) {
        Lease lease = leaseFinder.forChange(leaseId);
        if (request.type() == null) {
            throw new InvalidFieldException("type", "Choose move-in or move-out");
        }
        if (lease.isDraft()) {
            throw new BusinessRuleException("Activate the lease first");
        }
        leaseFinder.checkNotRenewed(lease);
        boolean exists = (request.type() == InspectionType.MOVE_IN ? moveIn(lease) : own(lease, request.type()))
                .isPresent();
        if (exists) {
            throw new ConflictException("This record already exists. Refresh the page to see it");
        }
        Inspection inspection = inspectionRepository.save(
                new Inspection(lease, request.type(), currentUser.get().id()));
        saveItems(inspection, request, Map.of());
        return toResponse(inspection);
    }

    @Override
    public InspectionResponse update(Long id, InspectionRequest request) {
        AtomicReference<InspectionResponse> response = new AtomicReference<>();
        fileService.deleteFiles(() -> {
            Inspection inspection = findForChange(id);
            Map<Long, InspectionItem> old = items(inspection).stream()
                    .collect(Collectors.toMap(InspectionItem::getId, Function.identity()));
            Set<Long> kept = request.items().stream().map(InspectionRequest.Room::id).filter(Objects::nonNull)
                    .collect(Collectors.toSet());
            if (!old.keySet().containsAll(kept)) {
                throw new NotFoundException("Room not found");
            }
            List<InspectionItem> removed = old.values().stream().filter(i -> !kept.contains(i.getId())).toList();
            List<InspectionPhoto> photos = photos(inspection, removed);
            photoRepository.deleteAll(photos);
            photoRepository.flush();
            itemRepository.deleteAll(removed);
            saveItems(inspection, request, old);
            response.set(toResponse(inspection));
            return photos.stream().map(InspectionPhoto::getFileId).toList();
        });
        return response.get();
    }

    @Override
    public PhotoResponse addPhoto(Long id, Long itemId, MultipartFile file) {
        Long companyId = currentUser.get().companyId();
        // Checked before the file is stored, and again under the lock.
        inspectionRepository.findById(id).filter(i -> i.getCompanyId().equals(companyId))
                .ifPresentOrElse(i -> leaseFinder.checkManaged(i.getLeaseId()), () -> {
                    throw notFound();
                });
        return fileService.savePhoto(file, fileId -> {
            Inspection inspection = findForChange(id);
            InspectionItem item = items(inspection).stream().filter(i -> i.getId().equals(itemId)).findFirst()
                    .orElseThrow(() -> new NotFoundException("Room not found"));
            if (photos(inspection, List.of(item)).size() >= MAX_PHOTOS) {
                throw new BusinessRuleException("A room can have 10 photos. Remove one first");
            }
            return leaseMapper.toPhoto(photoRepository.save(new InspectionPhoto(item, fileId)));
        });
    }

    @Override
    public void deletePhoto(Long id, Long photoId) {
        fileService.deleteFiles(() -> {
            Inspection inspection = findForChange(id);
            InspectionPhoto photo = photos(inspection, items(inspection)).stream()
                    .filter(p -> p.getId().equals(photoId)).findFirst()
                    .orElseThrow(() -> new NotFoundException("Photo not found"));
            photoRepository.delete(photo);
            photoRepository.flush();
            return List.of(photo.getFileId());
        });
    }

    @Override
    @Transactional
    public InspectionResponse acknowledge(Long id, AcknowledgeRequest request) {
        CurrentUser user = currentUser.get();
        Inspection inspection = inspectionRepository.findForChange(id, user.companyId())
                .orElseThrow(InspectionServiceImpl::notFound);
        leaseRepository.findByIdAndCompanyId(inspection.getLeaseId(), user.companyId())
                .filter(l -> l.getTenantId().equals(user.id()))
                .orElseThrow(InspectionServiceImpl::notFound);
        checkOpen(inspection);
        String comment = request.comment() == null || request.comment().isBlank() ? null : request.comment().trim();
        if (!request.acknowledged() && comment == null) {
            throw new InvalidFieldException("comment", "Write a comment");
        }
        if (comment != null) {
            inspection.setTenantComment(comment);
        }
        if (request.acknowledged()) {
            inspection.setAcknowledgedAt(clock.instant());
        }
        return toResponse(inspection);
    }

    /** For staff. The lock keeps the record the same while a tenant acknowledges it. */
    private Inspection findForChange(Long id) {
        Inspection inspection = inspectionRepository.findForChange(id, currentUser.get().companyId())
                .orElseThrow(InspectionServiceImpl::notFound);
        leaseFinder.checkManaged(inspection.getLeaseId());
        checkOpen(inspection);
        return inspection;
    }

    private static void checkOpen(Inspection inspection) {
        if (inspection.getAcknowledgedAt() != null) {
            throw new BusinessRuleException("The tenant acknowledged this record, so it cannot change");
        }
    }

    private Optional<Inspection> own(Lease lease, InspectionType type) {
        return inspectionRepository.findByCompanyIdAndLeaseId(lease.getCompanyId(), lease.getId()).stream()
                .filter(i -> i.getType() == type).findFirst();
    }

    /** After a renewal the tenant did not move in again, so the record of an earlier lease still counts. */
    private Optional<Inspection> moveIn(Lease lease) {
        Optional<Inspection> found = own(lease, InspectionType.MOVE_IN);
        while (found.isEmpty() && lease.getRenewedFromId() != null) {
            lease = leaseRepository.findByIdAndCompanyId(lease.getRenewedFromId(), lease.getCompanyId()).orElseThrow();
            found = own(lease, InspectionType.MOVE_IN);
        }
        return found;
    }

    private void saveItems(Inspection inspection, InspectionRequest request, Map<Long, InspectionItem> old) {
        int order = 0;
        for (InspectionRequest.Room room : request.items()) {
            InspectionItem item = room.id() == null ? null : old.get(room.id());
            if (item == null) {
                item = new InspectionItem(inspection);
            }
            item.setRoom(room.room().trim());
            item.setConditionNote(room.note().trim());
            item.setSortOrder(order++);
            itemRepository.save(item);
        }
    }

    private List<InspectionItem> items(Inspection inspection) {
        return itemRepository.findByCompanyIdAndInspectionIdOrderBySortOrderAscIdAsc(inspection.getCompanyId(),
                inspection.getId());
    }

    private List<InspectionPhoto> photos(Inspection inspection, List<InspectionItem> items) {
        return photoRepository.findByCompanyIdAndItemIdInOrderById(inspection.getCompanyId(),
                items.stream().map(InspectionItem::getId).toList());
    }

    private InspectionResponse toResponse(Inspection inspection) {
        List<InspectionItem> items = items(inspection);
        return leaseMapper.toInspection(inspection, items, photos(inspection, items));
    }

    private static NotFoundException notFound() {
        return new NotFoundException("Record not found");
    }
}
