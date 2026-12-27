package com.rentnest.rentnest.service.impl;

import com.rentnest.rentnest.dto.common.PageResponse;
import com.rentnest.rentnest.dto.property.PersonResponse;
import com.rentnest.rentnest.dto.property.PhotoResponse;
import com.rentnest.rentnest.dto.repair.RepairAnswerRequest;
import com.rentnest.rentnest.dto.repair.RepairAssignRequest;
import com.rentnest.rentnest.dto.repair.RepairFilter;
import com.rentnest.rentnest.dto.repair.RepairOptionsResponse;
import com.rentnest.rentnest.dto.repair.RepairRequest;
import com.rentnest.rentnest.dto.repair.RepairResponse;
import com.rentnest.rentnest.dto.repair.RepairStatusRequest;
import com.rentnest.rentnest.dto.repair.RepairSummaryResponse;
import com.rentnest.rentnest.dto.repair.RepairUpdateRequest;
import com.rentnest.rentnest.entity.MaintenanceHistory;
import com.rentnest.rentnest.entity.MaintenancePhoto;
import com.rentnest.rentnest.entity.MaintenanceRequest;
import com.rentnest.rentnest.entity.RepairSuggestion;
import com.rentnest.rentnest.entity.Unit;
import com.rentnest.rentnest.entity.User;
import com.rentnest.rentnest.entity.enums.NotificationType;
import com.rentnest.rentnest.entity.enums.PhotoStage;
import com.rentnest.rentnest.entity.enums.RepairCategory;
import com.rentnest.rentnest.entity.enums.RepairStatus;
import com.rentnest.rentnest.entity.enums.RepairUrgency;
import com.rentnest.rentnest.entity.enums.Role;
import com.rentnest.rentnest.exception.BusinessRuleException;
import com.rentnest.rentnest.exception.ConflictException;
import com.rentnest.rentnest.exception.InvalidFieldException;
import com.rentnest.rentnest.exception.NotFoundException;
import com.rentnest.rentnest.mapper.RepairMapper;
import com.rentnest.rentnest.repository.LeaseRepository;
import com.rentnest.rentnest.repository.LeaseRepository.LeaseRow;
import com.rentnest.rentnest.repository.MaintenanceHistoryRepository;
import com.rentnest.rentnest.repository.MaintenancePhotoRepository;
import com.rentnest.rentnest.repository.MaintenanceRequestRepository;
import com.rentnest.rentnest.repository.MaintenanceRequestRepository.RepairRow;
import com.rentnest.rentnest.repository.PropertyRepository;
import com.rentnest.rentnest.repository.RepairSuggestionRepository;
import com.rentnest.rentnest.repository.UnitRepository;
import com.rentnest.rentnest.repository.UserRepository;
import com.rentnest.rentnest.security.CurrentUser;
import com.rentnest.rentnest.security.CurrentUserProvider;
import com.rentnest.rentnest.security.PropertyScope;
import com.rentnest.rentnest.service.FileService;
import com.rentnest.rentnest.service.MaintenanceService;
import com.rentnest.rentnest.service.NotificationService;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
public class MaintenanceServiceImpl implements MaintenanceService {
    private static final int MAX_PHOTOS = 10;

    private final MaintenanceRequestRepository repairRepository;
    private final MaintenancePhotoRepository photoRepository;
    private final MaintenanceHistoryRepository historyRepository;
    private final RepairSuggestionRepository suggestionRepository;
    private final LeaseRepository leaseRepository;
    private final UnitRepository unitRepository;
    private final PropertyRepository propertyRepository;
    private final UserRepository userRepository;
    private final FileService fileService;
    private final NotificationService notificationService;
    private final RepairMapper repairMapper;
    private final CurrentUserProvider currentUser;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<RepairSummaryResponse> list(RepairFilter filter, int page, int size) {
        // Work to do: urgent first, then the oldest. Finished work: the newest first.
        boolean done = List.of(RepairFilter.DONE, RepairFilter.CLOSED, RepairFilter.ALL).contains(filter);
        Sort sort = done ? Sort.by(Sort.Direction.DESC, "r.id")
                : Sort.by(Sort.Order.desc("r.urgency"), Sort.Order.asc("r.id"));
        return PageResponse.of(repairRepository.findReadable(filter.getStatuses(), scope(),
                PageResponse.request(page, size, sort)), repairMapper::toSummary);
    }

    @Override
    @Transactional(readOnly = true)
    public RepairResponse get(Long id) {
        RepairRow row = readable(id);
        Long companyId = row.getRepair().getCompanyId();
        List<MaintenanceHistory> history = historyRepository.findByCompanyIdAndRequestIdOrderById(companyId, id);
        Map<Long, String> names = userRepository.findByCompanyIdAndIdIn(companyId,
                history.stream().map(MaintenanceHistory::getChangedBy).collect(Collectors.toSet())).stream()
                .collect(Collectors.toMap(User::getId, User::getFullName));
        return repairMapper.toResponse(row, photoRepository.findByCompanyIdAndRequestIdOrderById(companyId, id),
                history, names, suggestionRepository.findByCompanyIdAndRequestId(companyId, id).orElse(null),
                isTenant());
    }

    @Override
    @Transactional(readOnly = true)
    public RepairOptionsResponse options() {
        CurrentUser user = currentUser.get();
        if (isTenant()) {
            return new RepairOptionsResponse(leaseRepository.findCurrentOfTenant(user.companyId(), user.id(), today())
                    .stream().map(l -> repairMapper.toOption(l.getUnit(), l.getBuilding().getName())).toList(),
                    List.of());
        }
        return new RepairOptionsResponse(
                unitRepository.findAllVisible(scope()).stream()
                        .map(u -> repairMapper.toOption(u.getUnit(), u.getPropertyName())).toList(),
                userRepository.findByCompanyIdAndRoleInAndActiveTrueOrderByFullName(user.companyId(),
                        Set.of(Role.WORKER)).stream().map(w -> new PersonResponse(w.getId(), w.getFullName()))
                        .toList());
    }

    @Override
    @Transactional
    public RepairResponse report(RepairRequest request) {
        CurrentUser user = currentUser.get();
        Unit unit = (isTenant()
                ? leaseRepository.findCurrentOfTenant(user.companyId(), user.id(), today()).stream()
                        .map(LeaseRow::getUnit).filter(u -> u.getId().equals(request.unitId())).findFirst()
                : unitRepository.findVisible(request.unitId(), scope()))
                .orElseThrow(() -> new InvalidFieldException("unitId", "Choose one of your units"));
        MaintenanceRequest repair = new MaintenanceRequest(unit, user.id(), request.title().trim(),
                Texts.emptyToNull(request.description()));
        repair.setCategory(request.category() == null ? RepairCategory.OTHER : request.category());
        repair.setUrgency(request.urgency() == null ? RepairUrgency.MEDIUM : request.urgency());
        repairRepository.save(repair);
        historyRepository.save(new MaintenanceHistory(repair, null, user.id(), null));
        notificationService.tellStaff(propertyRepository.findByIdAndCompanyId(unit.getPropertyId(), user.companyId())
                .orElseThrow(), NotificationType.REPAIR_REPORTED, repair.getId(), user.id());
        return get(repair.getId());
    }

    @Override
    @Transactional
    public RepairResponse assign(Long id, RepairAssignRequest request) {
        MaintenanceRequest repair = findForChange(id);
        if (repair.getStatus() == RepairStatus.FIXED || repair.getStatus() == RepairStatus.CLOSED) {
            throw changed();
        }
        User worker = userRepository.findByIdAndCompanyId(request.workerId(), repair.getCompanyId())
                .filter(w -> w.getRole() == Role.WORKER && w.isActive())
                .orElseThrow(() -> new InvalidFieldException("workerId", "Choose a worker of your company"));
        if (worker.getId().equals(repair.getWorkerId())) {
            throw new InvalidFieldException("workerId", "%s already has this job".formatted(worker.getFullName()));
        }
        repair.setWorkerId(worker.getId());
        move(repair, RepairStatus.ASSIGNED, worker.getFullName());
        notificationService.tell(repair.getCompanyId(), worker.getId(), NotificationType.REPAIR_ASSIGNED, id);
        return get(id);
    }

    @Override
    @Transactional
    public RepairResponse changeStatus(Long id, RepairStatusRequest request) {
        MaintenanceRequest repair = findForChange(id);
        RepairStatus now = repair.getStatus();
        String note = Texts.emptyToNull(request.note());
        Role role = currentUser.get().role();
        switch (request.status()) {
            case IN_PROGRESS -> check(role != Role.TENANT, now == RepairStatus.ASSIGNED);
            case FIXED -> check(role != Role.TENANT, now == RepairStatus.IN_PROGRESS);
            case ASSIGNED -> {
                check(role != Role.WORKER, now == RepairStatus.FIXED);
                needNote(note, "Write what is still wrong");
            }
            case CLOSED -> {
                check(role != Role.TENANT && role != Role.WORKER, now == RepairStatus.FIXED
                        || now == RepairStatus.REPORTED || now == RepairStatus.ASSIGNED);
                if (now != RepairStatus.FIXED) {
                    needNote(note, "Write why no work is needed");
                }
            }
            case REPORTED -> throw new InvalidFieldException("status", "Choose another status");
        }
        if (request.cost() != null && role != Role.TENANT) {
            repair.setCost(request.cost());
        }
        move(repair, request.status(), note);
        tellAbout(repair, now);
        return get(id);
    }

    @Override
    @Transactional
    public RepairResponse update(Long id, RepairUpdateRequest request) {
        MaintenanceRequest repair = findForChange(id);
        if (currentUser.get().role() == Role.WORKER) {
            if (request.category() != null || request.urgency() != null) {
                throw new AccessDeniedException("Workers change only the cost");
            }
            if (repair.getStatus() == RepairStatus.CLOSED) {
                throw new BusinessRuleException("This job is closed, so its cost cannot change");
            }
        }
        if (request.category() != null) {
            repair.setCategory(request.category());
        }
        if (request.urgency() != null) {
            repair.setUrgency(request.urgency());
        }
        if (request.cost() != null) {
            repair.setCost(request.cost());
        }
        return get(id);
    }

    @Override
    @Transactional
    public RepairResponse answer(Long id, RepairAnswerRequest request) {
        MaintenanceRequest repair = findForChange(id);
        RepairSuggestion suggestion = suggestionRepository.findByCompanyIdAndRequestId(repair.getCompanyId(), id)
                .filter(s -> s.getQuestion() != null)
                .orElseThrow(() -> new BusinessRuleException("This repair has no question to answer"));
        if (suggestion.getAnswer() != null) {
            throw new ConflictException("This question was already answered");
        }
        if (repair.getStatus() == RepairStatus.CLOSED) {
            throw new BusinessRuleException("This repair is closed");
        }
        suggestion.setAnswer(request.answer().trim());
        return get(id);
    }

    @Override
    public PhotoResponse addPhoto(Long id, MultipartFile file) {
        // Checked before the file is stored, and again under the lock.
        readable(id);
        return fileService.savePhoto(file, fileId -> {
            MaintenanceRequest repair = findForChange(id);
            RepairStatus status = repair.getStatus();
            if (status == RepairStatus.CLOSED) {
                throw new BusinessRuleException("This repair is closed, so photos cannot be added");
            }
            PhotoStage stage = switch (currentUser.get().role()) {
                case TENANT -> PhotoStage.PROBLEM;
                case WORKER -> PhotoStage.WORK;
                default -> status == RepairStatus.REPORTED || status == RepairStatus.ASSIGNED ? PhotoStage.PROBLEM
                        : PhotoStage.WORK;
            };
            if (photoRepository.findByCompanyIdAndRequestIdOrderById(repair.getCompanyId(), id).stream()
                    .filter(p -> p.getStage() == stage).count() >= MAX_PHOTOS) {
                throw new BusinessRuleException("This repair already has 10 photos");
            }
            return repairMapper.toPhoto(photoRepository.save(new MaintenancePhoto(repair, fileId, stage)));
        });
    }

    private void tellAbout(MaintenanceRequest repair, RepairStatus before) {
        Long id = repair.getId();
        Long me = currentUser.get().id();
        switch (repair.getStatus()) {
            case ASSIGNED -> notificationService.tell(repair.getCompanyId(), repair.getWorkerId(),
                    NotificationType.REPAIR_REOPENED, id);
            case FIXED -> {
                if (!repair.getReportedBy().equals(me)) {
                    notificationService.tell(repair.getCompanyId(), repair.getReportedBy(),
                            NotificationType.REPAIR_FIXED, id);
                }
            }
            case CLOSED -> {
                if (before != RepairStatus.FIXED && !repair.getReportedBy().equals(me)) {
                    notificationService.tell(repair.getCompanyId(), repair.getReportedBy(),
                            NotificationType.REPAIR_CLOSED, id);
                }
            }
            default -> {
                // The page shows the other steps.
            }
        }
    }

    private void move(MaintenanceRequest repair, RepairStatus status, String note) {
        RepairStatus old = repair.getStatus();
        repair.setStatus(status);
        historyRepository.save(new MaintenanceHistory(repair, old, currentUser.get().id(), note));
    }

    private static void check(boolean roleAllowed, boolean stepAllowed) {
        if (!roleAllowed) {
            throw new AccessDeniedException("This role cannot do this step");
        }
        if (!stepAllowed) {
            throw changed();
        }
    }

    private static void needNote(String note, String message) {
        if (note == null) {
            throw new InvalidFieldException("note", message);
        }
    }

    private MaintenanceRequest findForChange(Long id) {
        MaintenanceRequest repair = repairRepository.findForChange(id, currentUser.get().companyId())
                .orElseThrow(MaintenanceServiceImpl::notFound);
        readable(id);
        return repair;
    }

    private RepairRow readable(Long id) {
        return repairRepository.findReadable(id, scope()).orElseThrow(MaintenanceServiceImpl::notFound);
    }

    private boolean isTenant() {
        return currentUser.get().role() == Role.TENANT;
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }

    private PropertyScope scope() {
        return PropertyScope.of(currentUser.get());
    }

    private static ConflictException changed() {
        return new ConflictException("This repair has moved on. Refresh the page to see where it is now");
    }

    private static NotFoundException notFound() {
        return new NotFoundException("Repair not found");
    }
}
