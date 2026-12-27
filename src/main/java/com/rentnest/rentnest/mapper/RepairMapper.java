package com.rentnest.rentnest.mapper;

import com.rentnest.rentnest.dto.property.PersonResponse;
import com.rentnest.rentnest.dto.property.PhotoResponse;
import com.rentnest.rentnest.dto.repair.RepairOptionsResponse.RepairUnit;
import com.rentnest.rentnest.dto.repair.RepairResponse;
import com.rentnest.rentnest.dto.repair.RepairSummaryResponse;
import com.rentnest.rentnest.entity.MaintenanceHistory;
import com.rentnest.rentnest.entity.MaintenancePhoto;
import com.rentnest.rentnest.entity.MaintenanceRequest;
import com.rentnest.rentnest.entity.RepairSuggestion;
import com.rentnest.rentnest.entity.Unit;
import com.rentnest.rentnest.entity.User;
import com.rentnest.rentnest.repository.MaintenanceRequestRepository.RepairRow;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class RepairMapper {
    public RepairSummaryResponse toSummary(RepairRow row) {
        MaintenanceRequest repair = row.getRepair();
        return new RepairSummaryResponse(repair.getId(), repair.getTitle(), repair.getCategory(), repair.getUrgency(),
                repair.getStatus(), row.getUnit().getName(), row.getBuilding().getName(),
                row.getWorker() == null ? null : row.getWorker().getFullName(), repair.getCreatedAt());
    }

    public RepairResponse toResponse(RepairRow row, List<MaintenancePhoto> photos, List<MaintenanceHistory> history,
            Map<Long, String> names, RepairSuggestion suggestion, boolean forTenant) {
        MaintenanceRequest repair = row.getRepair();
        User worker = row.getWorker();
        return new RepairResponse(repair.getId(), repair.getTitle(), repair.getDescription(), repair.getCategory(),
                repair.getUrgency(), repair.getStatus(), row.getUnit().getName(), row.getBuilding().getName(),
                row.getBuilding().getAddress(), row.getReporter().getFullName(),
                forTenant ? null : row.getReporter().getPhone(),
                worker == null ? null : new PersonResponse(worker.getId(), worker.getFullName()),
                forTenant ? null : repair.getCost(), repair.getCreatedAt(),
                photos.stream().map(p -> new RepairResponse.Photo(p.getId(), url(p), p.getStage())).toList(),
                history.stream().map(h -> new RepairResponse.Step(h.getOldStatus(), h.getNewStatus(),
                        names.get(h.getChangedBy()), h.getCreatedAt(), h.getNote())).toList(), toSuggestion(suggestion, forTenant));
    }

    private static RepairResponse.Suggestion toSuggestion(RepairSuggestion s, boolean forTenant) {
        if (s == null) {
            return null;
        }
        return forTenant ? new RepairResponse.Suggestion(null, null, null, s.getQuestion(), s.getAnswer())
                : new RepairResponse.Suggestion(s.getCategory(), s.getUrgency(), s.getSummary(), s.getQuestion(),
                        s.getAnswer());
    }

    public RepairUnit toOption(Unit unit, String propertyName) {
        return new RepairUnit(unit.getId(), unit.getName(), propertyName);
    }

    public PhotoResponse toPhoto(MaintenancePhoto photo) {
        return new PhotoResponse(photo.getId(), url(photo));
    }

    private static String url(MaintenancePhoto photo) {
        return "/api/files/" + photo.getFileId();
    }
}
