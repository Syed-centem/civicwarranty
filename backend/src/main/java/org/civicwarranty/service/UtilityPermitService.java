package org.civicwarranty.service;

import com.fasterxml.jackson.databind.node.ObjectNode;
import org.civicwarranty.domain.UtilityPermit;
import org.civicwarranty.domain.WorkspaceScope;
import org.civicwarranty.repository.UtilityPermitRepository;
import org.locationtech.jts.geom.Geometry;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Service
public class UtilityPermitService {

    private final UtilityPermitRepository permitRepository;
    private final GeometryUtils geometryUtils;
    private final AuditChainService auditChainService;

    public UtilityPermitService(UtilityPermitRepository permitRepository,
                                GeometryUtils geometryUtils,
                                AuditChainService auditChainService) {
        this.permitRepository = permitRepository;
        this.geometryUtils = geometryUtils;
        this.auditChainService = auditChainService;
    }

    @Transactional
    public PermitDto createPermit(WorkspaceScope scope,
                                  String sessionId,
                                  String permitNumber,
                                  String agencyName,
                                  String utilityType,
                                  String geometryGeoJsonOrWkt,
                                  LocalDate validFrom,
                                  LocalDate validTo,
                                  String actorEmail,
                                  String actorRole) {
        Geometry geom = geometryUtils.parseGeometry(geometryGeoJsonOrWkt);
        UtilityPermit permit = new UtilityPermit();
        permit.assignScope(scope, sessionId);
        permit.setPermitNumber(permitNumber);
        permit.setAgencyName(agencyName);
        permit.setUtilityType(utilityType.toUpperCase());
        permit.setGeometry(geom);
        permit.setValidFrom(validFrom);
        permit.setValidTo(validTo);
        permit.setStatus("ACTIVE");
        UtilityPermit saved = permitRepository.save(permit);

        auditChainService.appendEvent(scope, sessionId, "UTILITY_PERMIT", String.valueOf(saved.getId()),
                "PERMIT_REGISTERED", actorEmail, actorRole,
                Map.of("permitNumber", permitNumber, "utilityType", utilityType));
        return toDto(saved);
    }

    public List<PermitDto> listPermits(WorkspaceScope scope, String sessionId) {
        return permitRepository.findAllInScope(scope, sessionId).stream().map(this::toDto).toList();
    }

    public PermitDto toDto(UtilityPermit p) {
        return new PermitDto(p.getId(), p.getPermitNumber(), p.getAgencyName(), p.getUtilityType(),
                geometryUtils.toGeoJson(p.getGeometry()), p.getValidFrom(), p.getValidTo(), p.getStatus());
    }

    public record PermitDto(Long id, String permitNumber, String agencyName, String utilityType,
                            ObjectNode geometry, LocalDate validFrom, LocalDate validTo, String status) {}
}
