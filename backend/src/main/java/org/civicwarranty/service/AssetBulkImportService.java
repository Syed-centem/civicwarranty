package org.civicwarranty.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.civicwarranty.domain.AssetType;
import org.civicwarranty.domain.User;
import org.civicwarranty.domain.WorkspaceScope;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStreamReader;
import java.io.Reader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class AssetBulkImportService {

    public static final String CSV_HEADER_TEMPLATE =
            "assetCode,name,assetType,departmentCode,wardCode,zoneCode,contractorName,contractorRegNo,contractorEmail,"
                    + "contractTemplateCode,sanctionedCostInr,lengthKm,geometryWkt,certifiedCompletionDate,retentionRatePct,structuralWork\n";

    public static final String JSON_TEMPLATE = """
            [
              {
                "assetCode": "",
                "name": "",
                "assetType": "ROAD",
                "departmentCode": "PWD_ROADS",
                "wardCode": "",
                "zoneCode": "",
                "contractorName": "",
                "contractorRegNo": "",
                "contractorEmail": "",
                "contractTemplateCode": "CPWD_GCC_2023",
                "sanctionedCostInr": 0,
                "lengthKm": 0,
                "geometryGeoJsonOrWkt": "",
                "certifiedCompletionDate": "YYYY-MM-DD",
                "retentionRatePct": 5.0,
                "structuralWork": false
              }
            ]
            """;

    private final AssetService assetService;
    private final ObjectMapper objectMapper;

    public AssetBulkImportService(AssetService assetService, ObjectMapper objectMapper) {
        this.assetService = assetService;
        this.objectMapper = objectMapper;
    }

    public ImportResult importCsv(MultipartFile file, User actor) {
        List<RowError> errors = new ArrayList<>();
        List<String> importedCodes = new ArrayList<>();
        try (Reader reader = new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8);
             CSVParser parser = CSVFormat.DEFAULT.builder()
                     .setHeader()
                     .setSkipHeaderRecord(true)
                     .setTrim(true)
                     .build()
                     .parse(reader)) {
            int rowNum = 1;
            for (CSVRecord rec : parser) {
                rowNum++;
                try {
                    AssetService.CreateAssetCommand cmd = new AssetService.CreateAssetCommand(
                            require(rec, "assetCode"),
                            require(rec, "name"),
                            AssetType.valueOf(require(rec, "assetType").toUpperCase()),
                            require(rec, "departmentCode"),
                            require(rec, "wardCode"),
                            require(rec, "zoneCode"),
                            require(rec, "contractorName"),
                            require(rec, "contractorRegNo"),
                            require(rec, "contractorEmail"),
                            require(rec, "contractTemplateCode"),
                            new BigDecimal(require(rec, "sanctionedCostInr")),
                            rec.isMapped("lengthKm") && !rec.get("lengthKm").isBlank()
                                    ? new BigDecimal(rec.get("lengthKm")) : BigDecimal.ZERO,
                            require(rec, "geometryWkt"),
                            LocalDate.parse(require(rec, "certifiedCompletionDate")),
                            null,
                            rec.isMapped("structuralWork") && Boolean.parseBoolean(rec.get("structuralWork")),
                            null,
                            null,
                            rec.isMapped("retentionRatePct") && !rec.get("retentionRatePct").isBlank()
                                    ? new BigDecimal(rec.get("retentionRatePct")) : new BigDecimal("5.00"),
                            null
                    );
                    assetService.createAsset(WorkspaceScope.PRODUCTION, null, cmd, null,
                            actor.getEmail(), actor.getRole().getName().name());
                    importedCodes.add(cmd.assetCode());
                } catch (Exception e) {
                    errors.add(new RowError(rowNum, "row", e.getMessage()));
                }
            }
        } catch (Exception e) {
            errors.add(new RowError(0, "file", "Unable to parse CSV: " + e.getMessage()));
        }
        return new ImportResult(importedCodes.size(), errors.size(), importedCodes, errors);
    }

    public ImportResult importJson(MultipartFile file, User actor) {
        List<RowError> errors = new ArrayList<>();
        List<String> importedCodes = new ArrayList<>();
        try {
            List<Map<String, Object>> rows = objectMapper.readValue(file.getInputStream(), new TypeReference<>() {});
            int idx = 0;
            for (Map<String, Object> row : rows) {
                idx++;
                try {
                    AssetService.CreateAssetCommand cmd = new AssetService.CreateAssetCommand(
                            str(row, "assetCode"),
                            str(row, "name"),
                            AssetType.valueOf(str(row, "assetType").toUpperCase()),
                            str(row, "departmentCode"),
                            str(row, "wardCode"),
                            str(row, "zoneCode"),
                            str(row, "contractorName"),
                            str(row, "contractorRegNo"),
                            str(row, "contractorEmail"),
                            str(row, "contractTemplateCode"),
                            new BigDecimal(str(row, "sanctionedCostInr")),
                            row.get("lengthKm") != null ? new BigDecimal(row.get("lengthKm").toString()) : BigDecimal.ZERO,
                            str(row, "geometryGeoJsonOrWkt"),
                            LocalDate.parse(str(row, "certifiedCompletionDate")),
                            row.get("customDnpMonths") != null ? Integer.parseInt(row.get("customDnpMonths").toString()) : null,
                            row.get("structuralWork") != null && Boolean.parseBoolean(row.get("structuralWork").toString()),
                            null,
                            null,
                            row.get("retentionRatePct") != null ? new BigDecimal(row.get("retentionRatePct").toString()) : new BigDecimal("5.00"),
                            null
                    );
                    assetService.createAsset(WorkspaceScope.PRODUCTION, null, cmd, null,
                            actor.getEmail(), actor.getRole().getName().name());
                    importedCodes.add(cmd.assetCode());
                } catch (Exception e) {
                    errors.add(new RowError(idx, "row", e.getMessage()));
                }
            }
        } catch (Exception e) {
            errors.add(new RowError(0, "file", "Unable to parse JSON array: " + e.getMessage()));
        }
        return new ImportResult(importedCodes.size(), errors.size(), importedCodes, errors);
    }

    private String require(CSVRecord rec, String field) {
        if (!rec.isMapped(field) || rec.get(field) == null || rec.get(field).isBlank()) {
            throw new IllegalArgumentException("Missing required column: " + field);
        }
        return rec.get(field).trim();
    }

    private String str(Map<String, Object> row, String field) {
        Object val = row.get(field);
        if (val == null || val.toString().isBlank()) {
            throw new IllegalArgumentException("Missing required field: " + field);
        }
        return val.toString().trim();
    }

    public record RowError(int rowNumber, String field, String message) {}
    public record ImportResult(int importedCount, int failedCount, List<String> importedAssetCodes, List<RowError> errors) {}
}
