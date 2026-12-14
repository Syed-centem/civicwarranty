package org.civicwarranty.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.civicwarranty.domain.Asset;
import org.civicwarranty.domain.AssetType;
import org.civicwarranty.domain.User;
import org.civicwarranty.domain.WorkspaceScope;
import org.civicwarranty.service.AssetBulkImportService;
import org.civicwarranty.service.AssetService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/assets")
public class AssetController {

    private final AssetService assetService;
    private final AssetBulkImportService bulkImportService;

    public AssetController(AssetService assetService, AssetBulkImportService bulkImportService) {
        this.assetService = assetService;
        this.bulkImportService = bulkImportService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ENGINEER','AUDITOR','CONTRACTOR')")
    public List<AssetService.AssetDto> listProductionAssets() {
        return assetService.listAssets(WorkspaceScope.PRODUCTION, null, true);
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ENGINEER','AUDITOR')")
    public AssetService.AssetDto createAsset(@RequestPart("payload") @Valid CreateAssetRequest req,
                                             @RequestPart(value = "completionCert", required = false) MultipartFile cert,
                                             @AuthenticationPrincipal User actor) {
        Asset created = assetService.createAsset(
                WorkspaceScope.PRODUCTION, null,
                new AssetService.CreateAssetCommand(
                        req.assetCode(), req.name(), req.assetType(), req.departmentCode(),
                        req.wardCode(), req.zoneCode(), req.contractorName(), req.contractorRegNo(),
                        req.contractorEmail(), req.contractTemplateCode(), req.sanctionedCostInr(),
                        req.lengthKm(), req.geometryGeoJsonOrWkt(), req.certifiedCompletionDate(),
                        req.customDnpMonths(), req.structuralWork(), req.phasedHandoverDatesJson(),
                        req.specialistBondsJson(), req.retentionRatePct(), req.initialLockedRetentionInr()
                ),
                cert, actor.getEmail(), actor.getRole().getName().name());
        return assetService.toDto(created, true);
    }

    @GetMapping("/import/template.csv")
    @PreAuthorize("hasAnyRole('ENGINEER','AUDITOR')")
    public ResponseEntity<String> downloadCsvTemplate() {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=civicwarranty-assets-template.csv")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(AssetBulkImportService.CSV_HEADER_TEMPLATE);
    }

    @GetMapping("/import/template.json")
    @PreAuthorize("hasAnyRole('ENGINEER','AUDITOR')")
    public ResponseEntity<String> downloadJsonTemplate() {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=civicwarranty-assets-template.json")
                .contentType(MediaType.APPLICATION_JSON)
                .body(AssetBulkImportService.JSON_TEMPLATE);
    }

    @PostMapping(value = "/import/csv", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('ENGINEER','AUDITOR')")
    public AssetBulkImportService.ImportResult importCsv(@RequestPart("file") MultipartFile file,
                                                         @AuthenticationPrincipal User actor) {
        return bulkImportService.importCsv(file, actor);
    }

    @PostMapping(value = "/import/json", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('ENGINEER','AUDITOR')")
    public AssetBulkImportService.ImportResult importJson(@RequestPart("file") MultipartFile file,
                                                          @AuthenticationPrincipal User actor) {
        return bulkImportService.importJson(file, actor);
    }

    public record CreateAssetRequest(
            @NotBlank String assetCode,
            @NotBlank String name,
            @NotNull AssetType assetType,
            @NotBlank String departmentCode,
            @NotBlank String wardCode,
            @NotBlank String zoneCode,
            @NotBlank String contractorName,
            @NotBlank String contractorRegNo,
            @NotBlank String contractorEmail,
            @NotBlank String contractTemplateCode,
            @NotNull BigDecimal sanctionedCostInr,
            BigDecimal lengthKm,
            @NotBlank String geometryGeoJsonOrWkt,
            @NotNull LocalDate certifiedCompletionDate,
            Integer customDnpMonths,
            boolean structuralWork,
            String phasedHandoverDatesJson,
            String specialistBondsJson,
            BigDecimal retentionRatePct,
            BigDecimal initialLockedRetentionInr
    ) {}
}
