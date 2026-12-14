package org.civicwarranty.service;

import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

@Service
public class ScorecardService {

    private final EntityManager entityManager;

    public ScorecardService(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @SuppressWarnings("unchecked")
    public List<ContractorScoreRow> computeProductionScorecard() {
        String sql = """
                SELECT
                    a.contractor_reg_no,
                    a.contractor_name,
                    COUNT(DISTINCT a.id) AS total_assets,
                    COALESCE(SUM(DISTINCT_LEN.total_km), 0) AS total_km,
                    COALESCE(SUM(DISTINCT_LEN.total_cost_inr), 0) AS total_cost_inr,
                    COUNT(t.id) AS total_tickets,
                    SUM(CASE WHEN t.attribution = 'CONTRACTOR_DLP' AND t.state IN ('VERIFIED_RELEASE', 'ESCALATED_PENALTY', 'REPAIR_SUBMITTED', 'NOTICE_ISSUED', 'FREEZE_ACTIVE', 'JOINT_INSPECTION_LOGGED') THEN 1 ELSE 0 END) AS verified_dlp_defects,
                    AVG(CASE WHEN t.notice_issued_at IS NOT NULL AND t.verified_at IS NOT NULL
                        THEN TIMESTAMPDIFF(HOUR, t.notice_issued_at, t.verified_at) / 24.0 ELSE NULL END) AS avg_closure_days,
                    SUM(CASE WHEN t.confirmation_count > 1 OR t.state = 'ESCALATED_PENALTY' THEN 1 ELSE 0 END) AS repeat_or_escalated
                FROM assets a
                JOIN (
                    SELECT contractor_reg_no, SUM(length_km) AS total_km, SUM(sanctioned_cost_inr) AS total_cost_inr
                    FROM assets
                    WHERE workspace_scope = 'PRODUCTION'
                    GROUP BY contractor_reg_no
                ) DISTINCT_LEN ON DISTINCT_LEN.contractor_reg_no = a.contractor_reg_no
                LEFT JOIN defect_tickets t
                    ON t.asset_id = a.id AND t.workspace_scope = 'PRODUCTION'
                WHERE a.workspace_scope = 'PRODUCTION'
                GROUP BY a.contractor_reg_no, a.contractor_name, DISTINCT_LEN.total_km, DISTINCT_LEN.total_cost_inr
                ORDER BY verified_dlp_defects ASC, total_cost_inr DESC
                """;

        List<Object[]> rows = entityManager.createNativeQuery(sql).getResultList();
        List<ContractorScoreRow> result = new ArrayList<>();
        for (Object[] r : rows) {
            String regNo = String.valueOf(r[0]);
            String name = String.valueOf(r[1]);
            long totalAssets = ((Number) r[2]).longValue();
            BigDecimal totalKm = toBigDecimal(r[3]);
            BigDecimal totalCostInr = toBigDecimal(r[4]);
            long totalTickets = ((Number) r[5]).longValue();
            long verifiedDefects = r[6] != null ? ((Number) r[6]).longValue() : 0L;
            double avgClosureDays = r[7] != null ? ((Number) r[7]).doubleValue() : 0.0;
            long repeatCount = r[8] != null ? ((Number) r[8]).longValue() : 0L;

            double defectsPerKm = totalKm.compareTo(BigDecimal.ZERO) > 0
                    ? BigDecimal.valueOf(verifiedDefects).divide(totalKm, 2, RoundingMode.HALF_UP).doubleValue()
                    : 0.0;
            BigDecimal crores = totalCostInr.divide(new BigDecimal("10000000"), 4, RoundingMode.HALF_UP);
            double defectsPerCrore = crores.compareTo(BigDecimal.ZERO) > 0
                    ? BigDecimal.valueOf(verifiedDefects).divide(crores, 2, RoundingMode.HALF_UP).doubleValue()
                    : 0.0;
            double repeatRatePct = totalTickets > 0
                    ? Math.round((repeatCount * 10000.0) / totalTickets) / 100.0
                    : 0.0;

            result.add(new ContractorScoreRow(
                    regNo, name, totalAssets, totalKm, totalCostInr,
                    verifiedDefects, defectsPerKm, defectsPerCrore,
                    Math.round(avgClosureDays * 100.0) / 100.0, repeatRatePct
            ));
        }
        return result;
    }

    private BigDecimal toBigDecimal(Object val) {
        if (val == null) return BigDecimal.ZERO;
        if (val instanceof BigDecimal bd) return bd;
        return new BigDecimal(val.toString());
    }

    public record ContractorScoreRow(
            String contractorRegNo,
            String contractorName,
            long totalAssets,
            BigDecimal totalKm,
            BigDecimal totalSanctionedCostInr,
            long verifiedDlpDefects,
            double verifiedDefectsPerKm,
            double verifiedDefectsPerCroreInr,
            double avgNoticeToClosureDays,
            double repeatFailureRatePct
    ) {}
}
