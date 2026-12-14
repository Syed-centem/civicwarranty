package org.civicwarranty.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.civicwarranty.domain.AuditEvent;
import org.civicwarranty.domain.WorkspaceScope;
import org.civicwarranty.repository.AuditEventRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

@Service
public class AuditChainService {

    public static final String GENESIS_HASH = "0".repeat(64);

    private final AuditEventRepository auditEventRepository;
    private final ObjectMapper objectMapper;

    public AuditChainService(AuditEventRepository auditEventRepository, ObjectMapper objectMapper) {
        this.auditEventRepository = auditEventRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public AuditEvent appendEvent(WorkspaceScope scope,
                                  String sandboxSessionId,
                                  String entityType,
                                  String entityId,
                                  String action,
                                  String actorUsername,
                                  String actorRole,
                                  Map<String, Object> payload) {
        String effectiveSession = scope == WorkspaceScope.SANDBOX ? sandboxSessionId : null;
        AuditEvent latest = auditEventRepository.findLatestInScope(scope, effectiveSession).orElse(null);

        long nextSeq = latest == null ? 1L : latest.getSequenceNo() + 1L;
        String prevHash = latest == null ? GENESIS_HASH : latest.getEventHash();
        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        String payloadJson = serializePayload(payload);
        String eventHash = computeEventHash(prevHash, nextSeq, entityType, entityId, action, actorUsername, actorRole, payloadJson, now);

        AuditEvent event = new AuditEvent();
        event.assignScope(scope, effectiveSession);
        event.setSequenceNo(nextSeq);
        event.setEntityType(entityType);
        event.setEntityId(entityId);
        event.setAction(action);
        event.setActorUsername(actorUsername);
        event.setActorRole(actorRole);
        event.setPayloadJson(payloadJson);
        event.setPrevHash(prevHash);
        event.setEventHash(eventHash);
        event.setCreatedAt(now);
        return auditEventRepository.save(event);
    }

    @Transactional(readOnly = true)
    public VerificationResult verifyChain(WorkspaceScope scope, String sandboxSessionId) {
        String effectiveSession = scope == WorkspaceScope.SANDBOX ? sandboxSessionId : null;
        List<AuditEvent> events = auditEventRepository.findChainInScope(scope, effectiveSession);
        String expectedPrev = GENESIS_HASH;
        long expectedSeq = 1L;

        for (AuditEvent event : events) {
            if (event.getSequenceNo() != expectedSeq) {
                return new VerificationResult(false, events.size(), event.getId(),
                        "Sequence gap at event id=" + event.getId() + ": expected " + expectedSeq + " but got " + event.getSequenceNo());
            }
            if (!expectedPrev.equals(event.getPrevHash())) {
                return new VerificationResult(false, events.size(), event.getId(),
                        "Broken prev_hash link at sequence " + event.getSequenceNo() + " (event id=" + event.getId() + ")");
            }
            String recomputed = computeEventHash(
                    event.getPrevHash(),
                    event.getSequenceNo(),
                    event.getEntityType(),
                    event.getEntityId(),
                    event.getAction(),
                    event.getActorUsername(),
                    event.getActorRole(),
                    event.getPayloadJson(),
                    event.getCreatedAt().truncatedTo(ChronoUnit.MICROS)
            );
            if (!recomputed.equals(event.getEventHash())) {
                return new VerificationResult(false, events.size(), event.getId(),
                        "Tampered payload or hash mismatch at sequence " + event.getSequenceNo() + " (event id=" + event.getId() + ")");
            }
            expectedPrev = event.getEventHash();
            expectedSeq++;
        }
        return new VerificationResult(true, events.size(), null,
                events.isEmpty() ? "Empty audit chain verified." : "All " + events.size() + " SHA-256 chained audit events verified intact.");
    }

    public List<AuditEvent> listChain(WorkspaceScope scope, String sandboxSessionId) {
        return auditEventRepository.findChainInScope(scope, scope == WorkspaceScope.SANDBOX ? sandboxSessionId : null);
    }

    public static String computeEventHash(String prevHash,
                                          long sequenceNo,
                                          String entityType,
                                          String entityId,
                                          String action,
                                          String actorUsername,
                                          String actorRole,
                                          String payloadJson,
                                          Instant createdAt) {
        String canonical = String.join("|",
                prevHash,
                String.valueOf(sequenceNo),
                entityType,
                entityId,
                action,
                actorUsername,
                actorRole,
                canonicalizeJsonOrRaw(payloadJson),
                createdAt.truncatedTo(ChronoUnit.MICROS).toString());
        return HashUtils.sha256Hex(canonical);
    }

    private static String canonicalizeJsonOrRaw(String json) {
        // MySQL JSON columns may normalize whitespace on read; strip insignificant whitespace or sort keys consistently
        try {
            ObjectMapper om = new ObjectMapper();
            om.configure(com.fasterxml.jackson.databind.SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS, true);
            Object tree = om.readValue(json, Object.class);
            return om.writeValueAsString(tree);
        } catch (Exception e) {
            return json;
        }
    }

    private String serializePayload(Map<String, Object> payload) {
        try {
            ObjectMapper sortedMapper = objectMapper.copy();
            sortedMapper.configure(com.fasterxml.jackson.databind.SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS, true);
            return sortedMapper.writeValueAsString(payload == null ? Map.of() : payload);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize audit payload", e);
        }
    }

    public record VerificationResult(boolean valid, int totalEvents, Long brokenEventId, String message) {}
}
