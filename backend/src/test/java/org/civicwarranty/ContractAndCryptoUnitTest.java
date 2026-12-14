package org.civicwarranty;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.civicwarranty.config.AppProperties;
import org.civicwarranty.controller.ApiException;
import org.civicwarranty.domain.*;
import org.civicwarranty.repository.*;
import org.civicwarranty.service.*;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ContractAndCryptoUnitTest {

    private static Path testKeystorePath;

    @BeforeAll
    static void createTestPkcs12Keystore() {
        testKeystorePath = Path.of("src/test/resources/test-dsc.p12");
        assertTrue(java.nio.file.Files.exists(testKeystorePath), "Missing test-dsc.p12 in src/test/resources");
    }

    @Test
    void pkcs12SignatureSignsAndDetectsPayloadTampering() {
        AppProperties props = new AppProperties();
        props.getDsc().setKeystorePath(testKeystorePath.toString());
        props.getDsc().setKeystorePassword("testpass123");
        props.getDsc().setKeyAlias("test-dsc");

        DscSignatureRepository dscRepo = mock(DscSignatureRepository.class);
        when(dscRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        DscSigningService service = new DscSigningService(props, dscRepo);
        String payload = "PRODUCTION|101|RD-001|TRANCHE_2|1250000.00";
        DscSignature sig = service.signAndStore(WorkspaceScope.PRODUCTION, null, "TRANCHE_2", 101L, payload, 1L);

        assertTrue(sig.isVerified());
        assertNotNull(sig.getCertificateSerial());
        assertTrue(service.verifyRecord(sig, payload));
        assertFalse(service.verifyRecord(sig, payload + "|TAMPERED"));
    }

    @Test
    void contractRuleEngineComputesStatutoryDlpWindows() {
        ContractTemplateRepository tplRepo = mock(ContractTemplateRepository.class);
        DepartmentGovernanceRepository govRepo = mock(DepartmentGovernanceRepository.class);
        AuditChainService audit = mock(AuditChainService.class);

        ContractTemplate cpwd = new ContractTemplate();
        cpwd.setCode("CPWD_GCC_2023");
        cpwd.setStandardDlpMonths(12);
        cpwd.setMinorNonRoadDlpMonths(6);
        cpwd.setMinorCostThresholdInr(new BigDecimal("1000000.00"));
        cpwd.setStructuralDlpMonths(60);

        ContractTemplate pmgsy = new ContractTemplate();
        pmgsy.setCode("PMGSY_5YR");
        pmgsy.setStandardDlpMonths(60);

        ContractTemplate fidic = new ContractTemplate();
        fidic.setCode("FIDIC_DNP");
        fidic.setStandardDlpMonths(12);
        fidic.setCustomizableDnp(true);

        when(tplRepo.findByCode("CPWD_GCC_2023")).thenReturn(Optional.of(cpwd));
        when(tplRepo.findByCode("PMGSY_5YR")).thenReturn(Optional.of(pmgsy));
        when(tplRepo.findByCode("FIDIC_DNP")).thenReturn(Optional.of(fidic));

        ContractRuleService rules = new ContractRuleService(tplRepo, govRepo, audit);
        LocalDate start = LocalDate.of(2026, 1, 1);

        assertEquals(LocalDate.of(2026, 7, 1),
                rules.computeDlpExpiry("CPWD_GCC_2023", AssetType.DRAIN, new BigDecimal("950000"), start, null, false));
        assertEquals(LocalDate.of(2027, 1, 1),
                rules.computeDlpExpiry("CPWD_GCC_2023", AssetType.ROAD, new BigDecimal("950000"), start, null, false));
        assertEquals(LocalDate.of(2031, 1, 1),
                rules.computeDlpExpiry("CPWD_GCC_2023", AssetType.BRIDGE, new BigDecimal("5000000"), start, null, true));
        assertEquals(LocalDate.of(2031, 1, 1),
                rules.computeDlpExpiry("PMGSY_5YR", AssetType.ROAD, new BigDecimal("40000000"), start, null, false));
        assertEquals(LocalDate.of(2028, 1, 1),
                rules.computeDlpExpiry("FIDIC_DNP", AssetType.WATER_PIPELINE, new BigDecimal("5000000"), start, 24, false));
    }

    @Test
    void auditHashChainDetectsTamperedRow() {
        AuditEventRepository repo = mock(AuditEventRepository.class);
        List<AuditEvent> store = new ArrayList<>();
        when(repo.findLatestInScope(any(), any())).thenAnswer(inv ->
                store.isEmpty() ? Optional.empty() : Optional.of(store.get(store.size() - 1)));
        when(repo.save(any())).thenAnswer(inv -> {
            AuditEvent ev = inv.getArgument(0);
            store.add(ev);
            return ev;
        });
        when(repo.findChainInScope(any(), any())).thenReturn(store);

        AuditChainService chain = new AuditChainService(repo, new ObjectMapper());
        chain.appendEvent(WorkspaceScope.PRODUCTION, null, "ASSET", "1", "ASSET_REGISTERED", "eng@gov.in", "ENGINEER",
                Map.of("assetCode", "RD-001"));
        chain.appendEvent(WorkspaceScope.PRODUCTION, null, "DEFECT_TICKET", "10", "NOTICE_ISSUED", "eng@gov.in", "ENGINEER",
                Map.of("noticeDays", 14));

        assertTrue(chain.verifyChain(WorkspaceScope.PRODUCTION, null).valid());

        // Tamper with payload of event 1
        store.get(0).setPayloadJson("{\"assetCode\":\"RD-TAMPERED\"}");
        AuditChainService.VerificationResult tampered = chain.verifyChain(WorkspaceScope.PRODUCTION, null);
        assertFalse(tampered.valid());
        assertTrue(tampered.message().contains("Tampered payload"));
    }

    @Test
    void stateMachineAndGeofenceGuardsEnforceContracts() {
        DefectTicketRepository ticketRepo = mock(DefectTicketRepository.class);
        DefectConfirmationRepository confRepo = mock(DefectConfirmationRepository.class);
        AssetRepository assetRepo = mock(AssetRepository.class);
        UtilityPermitRepository permitRepo = mock(UtilityPermitRepository.class);
        SandboxSessionRepository sandboxRepo = mock(SandboxSessionRepository.class);
        ContractRuleService ruleService = mock(ContractRuleService.class);
        GeometryUtils geo = new GeometryUtils(new ObjectMapper());
        StorageService storage = mock(StorageService.class);
        EmailNotificationService email = mock(EmailNotificationService.class);
        DscSigningService dsc = mock(DscSigningService.class);
        AuditChainService audit = mock(AuditChainService.class);

        AppProperties props = new AppProperties();
        props.setRepairGeofenceMeters(100.0);

        DefectService defectService = new DefectService(
                ticketRepo, confRepo, assetRepo, permitRepo, sandboxRepo,
                ruleService, geo, storage, email, dsc, audit, props);

        DefectTicket tk = new DefectTicket();
        ReflectionTestUtils.setField(tk, "id", 1L);
        tk.setTicketCode("DEF-TEST1");
        tk.setAssetId(1L);
        tk.setLocation(geo.createPoint(12.9755, 77.6080));
        tk.setState(DefectState.LOCKED);

        Asset asset = new Asset();
        ReflectionTestUtils.setField(asset, "id", 1L);
        asset.setAssetCode("RD-TEST-1");
        asset.setName("Test Arterial Road");
        asset.setContractTemplateCode("CPWD_GCC_2023");
        asset.setContractorName("Test Infra Ltd");
        asset.setContractorRegNo("KA-001");
        asset.setLockedRetentionInr(new BigDecimal("500000.00"));
        when(ticketRepo.findByIdInScope(1L, WorkspaceScope.PRODUCTION, null)).thenReturn(Optional.of(tk));
        when(assetRepo.findByIdInScope(1L, WorkspaceScope.PRODUCTION, null)).thenReturn(Optional.of(asset));

        // Illegal transition: LOCKED -> VERIFIED_RELEASE directly
        ApiException illegal = assertThrows(ApiException.class, () ->
                defectService.verifyRepairAndSignOff(WorkspaceScope.PRODUCTION, null, 1L, 1L, "aud@gov.in", "AUDITOR"));
        assertEquals(HttpStatus.CONFLICT, illegal.getStatus());

        // Enforce 100m geofence when in JOINT_INSPECTION_LOGGED
        tk.setState(DefectState.JOINT_INSPECTION_LOGGED);
        when(ticketRepo.computeRepairDistanceMeters(eq(1L), eq("PRODUCTION"), isNull(), anyString()))
                .thenReturn(245.5);
        MockMultipartFile photo = new MockMultipartFile("photo", "repair.jpg", "image/jpeg", "img".getBytes());

        ApiException geofenceErr = assertThrows(ApiException.class, () ->
                defectService.submitRepair(WorkspaceScope.PRODUCTION, null, 1L,
                        12.9780, 77.6080, null, photo, "con@firm.in", "CONTRACTOR"));
        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, geofenceErr.getStatus());

        // Valid repair within 100m succeeds
        when(ticketRepo.computeRepairDistanceMeters(eq(1L), eq("PRODUCTION"), isNull(), anyString()))
                .thenReturn(14.2);
        when(storage.uploadEvidence(eq(WorkspaceScope.PRODUCTION), isNull(), eq("repairs"), any(), isNull()))
                .thenReturn(new StorageService.StoredObject("prod/repairs/r1.jpg", "abc123", 3));
        when(ticketRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        DefectService.TicketDto repaired = defectService.submitRepair(WorkspaceScope.PRODUCTION, null, 1L,
                12.9756, 77.6080, null, photo, "con@firm.in", "CONTRACTOR");
        assertEquals(DefectState.REPAIR_SUBMITTED.name(), repaired.state());

        // Real OpenPDF generation check
        PdfNoticeService pdfService = new PdfNoticeService(ticketRepo, assetRepo, geo);
        byte[] pdfBytes = pdfService.generateDefectNoticePdf(WorkspaceScope.PRODUCTION, null, 1L);
        assertTrue(pdfBytes.length > 500);
        assertEquals("%PDF-", new String(pdfBytes, 0, 5));
    }
}
