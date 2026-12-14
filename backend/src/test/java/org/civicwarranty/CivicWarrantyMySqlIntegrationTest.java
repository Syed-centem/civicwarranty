package org.civicwarranty;

import org.civicwarranty.controller.ApiException;
import org.civicwarranty.domain.AssetType;
import org.civicwarranty.domain.DefectState;
import org.civicwarranty.domain.WorkspaceScope;
import org.civicwarranty.repository.AuditEventRepository;
import org.civicwarranty.service.*;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.MySQLContainer;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;

@SpringBootTest
class CivicWarrantyMySqlIntegrationTest {

    private static MySQLContainer<?> mysqlContainer;
    private static Path tempKeystore;

    @MockBean
    private S3Client s3Client;

    @MockBean
    private JavaMailSender mailSender;

    @Autowired
    private SandboxTourService sandboxTourService;

    @Autowired
    private DefectService defectService;

    @Autowired
    private RetentionLedgerService ledgerService;

    @Autowired
    private AssetService assetService;

    @Autowired
    private OpenDataExportService exportService;

    @Autowired
    private ScorecardService scorecardService;

    @Autowired
    private AuditChainService auditChainService;

    @Autowired
    private AuditEventRepository auditEventRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeAll
    static void checkEnvironment() {
        String customUrl = System.getProperty("test.mysql.url");
        boolean dockerOk = false;
        try {
            dockerOk = DockerClientFactory.instance().isDockerAvailable();
        } catch (Throwable ignored) {
        }
        Assumptions.assumeTrue(dockerOk || customUrl != null,
                "Skipping MySQL 8.x integration test: neither Docker nor -Dtest.mysql.url is available");

        if (customUrl == null) {
            mysqlContainer = new MySQLContainer<>("mysql:8.0")
                    .withDatabaseName("civicwarranty_test")
                    .withUsername("civic")
                    .withPassword("civicpass");
            mysqlContainer.start();
        }

        tempKeystore = Path.of("src/test/resources/test-dsc.p12");
        assertTrue(Files.exists(tempKeystore));
    }

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) {
        String customUrl = System.getProperty("test.mysql.url");
        if (customUrl != null) {
            registry.add("spring.datasource.url", () -> customUrl);
            registry.add("spring.datasource.username", () -> System.getProperty("test.mysql.user", "root"));
            registry.add("spring.datasource.password", () -> System.getProperty("test.mysql.password", ""));
        } else if (mysqlContainer != null) {
            registry.add("spring.datasource.url", mysqlContainer::getJdbcUrl);
            registry.add("spring.datasource.username", mysqlContainer::getUsername);
            registry.add("spring.datasource.password", mysqlContainer::getPassword);
        }
        registry.add("spring.mail.host", () -> "localhost");
        registry.add("spring.mail.port", () -> "1025");
        registry.add("app.jwt.secret", () -> "integration-test-jwt-secret-key-at-least-32-chars");
        registry.add("app.s3.endpoint", () -> "http://localhost:9000");
        registry.add("app.s3.bucket", () -> "civicwarranty-test");
        registry.add("app.s3.access-key", () -> "minioadmin");
        registry.add("app.s3.secret-key", () -> "minioadmin123");
        registry.add("app.dsc.keystore-path", () -> tempKeystore.toAbsolutePath().toString());
        registry.add("app.dsc.keystore-password", () -> "testpass123");
        registry.add("app.dsc.key-alias", () -> "test-dsc");
    }

    @Test
    void fullSpatialWorkflowIsolationSignatureAndTamperDetection() {
        Mockito.when(s3Client.headBucket(any(HeadBucketRequest.class)))
                .thenReturn(HeadBucketResponse.builder().build());
        Mockito.when(s3Client.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
                .thenReturn(PutObjectResponse.builder().build());
        Mockito.when(s3Client.listObjectsV2(any(ListObjectsV2Request.class)))
                .thenReturn(ListObjectsV2Response.builder().build());

        // 1. Verify PRODUCTION starts completely empty of assets/tickets
        assertTrue(assetService.listAssets(WorkspaceScope.PRODUCTION, null, false).isEmpty());
        assertTrue(scorecardService.computeProductionScorecard().isEmpty());

        // 2. Provision isolated SANDBOX session
        SandboxTourService.SandboxSessionState state = sandboxTourService.createSession("it-sandbox@civicwarranty.local");
        String sid = state.session().getId();
        assertEquals(2, state.assets().size());

        // Confirm PRODUCTION remains strictly isolated from SANDBOX records
        assertTrue(assetService.listAssets(WorkspaceScope.PRODUCTION, null, false).isEmpty());
        assertEquals(0, ((java.util.List<?>) exportService.exportOcdsV115().get("releases")).size());
        assertThrows(ApiException.class, () -> assetService.getPublicAssetCard("SBX-RD-001"));

        // 3. Spatial Deduplication (35m): submit 2 defects 12m apart on SBX-RD-001, plus 1 defect 150m away
        MockMultipartFile photo = new MockMultipartFile("photo", "pothole.jpg", "image/jpeg", "fake-jpg-bytes".getBytes());
        String sha = HashUtils.sha256Hex("fake-jpg-bytes".getBytes());

        DefectService.IntakeResult r1 = defectService.submitDefect(
                WorkspaceScope.SANDBOX, sid, "SBX-RD-001",
                12.97550, 77.60800, 5.0, "Pothole 1", "Monsoon damage", "en",
                "Citizen A", null, sha, photo);
        assertFalse(r1.deduplicated());
        assertEquals(1, r1.confirmationCount());

        DefectService.IntakeResult r2 = defectService.submitDefect(
                WorkspaceScope.SANDBOX, sid, "SBX-RD-001",
                12.97560, 77.60805, 6.0, "Pothole 2", "Same pothole ~12m away", "en",
                "Citizen B", null, sha, photo);
        assertTrue(r2.deduplicated());
        assertEquals(2, r2.confirmationCount());
        assertEquals(r1.ticket().id(), r2.ticket().id());

        DefectService.IntakeResult r3Far = defectService.submitDefect(
                WorkspaceScope.SANDBOX, sid, "SBX-RD-001",
                12.97550, 77.61050, 6.0, "Far pothole", "Different stretch > 200m away", "en",
                "Citizen C", null, sha, photo);
        assertFalse(r3Far.deduplicated());

        // 4. State machine guards + Freeze + Notice email ([SANDBOX])
        Long tkId = r1.ticket().id();
        assertThrows(ApiException.class, () ->
                defectService.issueNotice(WorkspaceScope.SANDBOX, sid, tkId, 14, "eng@sbx", "ENGINEER"));

        DefectService.TicketDto frozen = defectService.freezeRetention(WorkspaceScope.SANDBOX, sid, tkId, "eng@sbx", "ENGINEER");
        assertEquals(DefectState.FREEZE_ACTIVE.name(), frozen.state());

        DefectService.TicketDto noticed = defectService.issueNotice(WorkspaceScope.SANDBOX, sid, tkId, 14, "eng@sbx", "ENGINEER");
        assertEquals(DefectState.NOTICE_ISSUED.name(), noticed.state());
        verify(mailSender, atLeastOnce()).send(any(SimpleMailMessage.class));

        defectService.logJointInspection(WorkspaceScope.SANDBOX, sid, tkId, "Joint check ok", "eng@sbx", "ENGINEER");

        // 5. 100m Geofence enforcement on repair photo
        ApiException outsideGeofence = assertThrows(ApiException.class, () ->
                defectService.submitRepair(WorkspaceScope.SANDBOX, sid, tkId,
                        12.97800, 77.60800, sha, photo, "con@sbx", "CONTRACTOR"));
        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, outsideGeofence.getStatus());

        DefectService.TicketDto repaired = defectService.submitRepair(WorkspaceScope.SANDBOX, sid, tkId,
                12.97562, 77.60802, sha, photo, "con@sbx", "CONTRACTOR");
        assertEquals(DefectState.REPAIR_SUBMITTED.name(), repaired.state());

        // 6. X.509 PKCS#12 DSC sign-off on repair verification & audit chain integrity
        DefectService.TicketDto verified = defectService.verifyRepairAndSignOff(
                WorkspaceScope.SANDBOX, sid, tkId, null, "aud@sbx", "AUDITOR");
        assertEquals(DefectState.VERIFIED_RELEASE.name(), verified.state());
        assertNotNull(verified.dscSignatureId());

        assertTrue(auditChainService.verifyChain(WorkspaceScope.SANDBOX, sid).valid());

        // 7. SHA-256 chain tamper detection directly on MySQL row
        jdbcTemplate.update(
                "UPDATE audit_events SET action = 'TAMPERED_ACTION' WHERE workspace_scope = 'SANDBOX' AND sandbox_session_id = ? AND sequence_no = 1",
                sid);
        AuditChainService.VerificationResult tampered = auditChainService.verifyChain(WorkspaceScope.SANDBOX, sid);
        assertFalse(tampered.valid());

        // 8. Delete sandbox session purges all rows cleanly
        sandboxTourService.deleteSession(sid);
        Integer remaining = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM assets WHERE workspace_scope = 'SANDBOX' AND sandbox_session_id = ?",
                Integer.class, sid);
        assertEquals(0, remaining);
    }
}
