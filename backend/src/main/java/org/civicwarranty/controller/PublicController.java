package org.civicwarranty.controller;

import org.civicwarranty.domain.Asset;
import org.civicwarranty.domain.WorkspaceScope;
import org.civicwarranty.repository.AssetRepository;
import org.civicwarranty.repository.DefectTicketRepository;
import org.civicwarranty.service.AssetService;
import org.civicwarranty.service.DefectService;
import org.civicwarranty.service.ScorecardService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/public")
public class PublicController {

    private final AssetService assetService;
    private final DefectService defectService;
    private final ScorecardService scorecardService;
    private final AssetRepository assetRepository;
    private final DefectTicketRepository ticketRepository;

    public PublicController(AssetService assetService,
                            DefectService defectService,
                            ScorecardService scorecardService,
                            AssetRepository assetRepository,
                            DefectTicketRepository ticketRepository) {
        this.assetService = assetService;
        this.defectService = defectService;
        this.scorecardService = scorecardService;
        this.assetRepository = assetRepository;
        this.ticketRepository = ticketRepository;
    }

    @GetMapping("/health")
    public java.util.Map<String, Object> health() {
        return java.util.Map.of("status", "UP", "service", "civicwarranty-backend");
    }

    @GetMapping("/assets/{assetCode}")
    public AssetService.AssetDto getPublicAssetCard(@PathVariable String assetCode) {
        return assetService.getPublicAssetCard(assetCode);
    }

    @GetMapping("/assets/lookup")
    public List<AssetService.AssetDto> lookupAssetsByGps(@RequestParam double lat,
                                                         @RequestParam double lng,
                                                         @RequestParam(defaultValue = "200") double radiusMeters) {
        return assetService.lookupByGps(WorkspaceScope.PRODUCTION, null, lat, lng, radiusMeters);
    }

    @GetMapping("/assets/{assetCode}/tickets")
    public List<DefectService.TicketDto> getPublicAssetTickets(@PathVariable String assetCode) {
        Asset asset = assetRepository.findByAssetCodeInScope(assetCode, WorkspaceScope.PRODUCTION, null)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Production asset not found: " + assetCode));
        return ticketRepository.findByAssetInScope(asset.getId(), WorkspaceScope.PRODUCTION, null).stream()
                .map(t -> defectService.getTicket(WorkspaceScope.PRODUCTION, null, t.getId(), false))
                .toList();
    }

    @PostMapping(value = "/defects", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public DefectService.IntakeResult submitPublicDefect(
            @RequestParam(required = false) String assetCode,
            @RequestParam double lat,
            @RequestParam double lng,
            @RequestParam(required = false) Double accuracyMeters,
            @RequestParam String title,
            @RequestParam String description,
            @RequestParam(defaultValue = "en") String languageCode,
            @RequestParam(required = false) String reporterName,
            @RequestParam(required = false) String reporterContact,
            @RequestParam(required = false) String clientSha256,
            @RequestPart(value = "photo", required = false) MultipartFile photo) {
        return defectService.submitDefect(
                WorkspaceScope.PRODUCTION, null, assetCode,
                lat, lng, accuracyMeters, title, description,
                languageCode, reporterName, reporterContact, clientSha256, photo);
    }

    @GetMapping("/scorecard")
    public List<ScorecardService.ContractorScoreRow> getScorecard() {
        return scorecardService.computeProductionScorecard();
    }
}
