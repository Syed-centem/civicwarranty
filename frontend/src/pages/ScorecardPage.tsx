import { useEffect, useState } from 'react';
import { BarChart3, Download, ShieldCheck, AlertTriangle } from 'lucide-react';
import { apiFetch, AuditVerificationResult } from '../lib/api';

interface ScorecardRow {
  contractorRegNo: string;
  contractorName: string;
  totalAssets: number;
  totalKm: number;
  totalSanctionedCostInr: number;
  verifiedDlpDefects: number;
  verifiedDefectsPerKm: number;
  verifiedDefectsPerCroreInr: number;
  avgNoticeToClosureDays: number;
  repeatFailureRatePct: number;
}

export function ScorecardPage() {
  const [rows, setRows] = useState<ScorecardRow[]>([]);
  const [auditVerify, setAuditVerify] = useState<AuditVerificationResult | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    Promise.all([
      apiFetch<ScorecardRow[]>('/api/public/scorecard'),
      apiFetch<AuditVerificationResult>('/api/audit/verify'),
    ])
      .then(([scoreRows, verifyRes]) => {
        setRows(scoreRows);
        setAuditVerify(verifyRes);
      })
      .catch((e) => setError((e as Error).message));
  }, []);

  return (
    <div className="space-y-6">
      <div className="bg-white rounded-xl border border-slate-200 p-6 shadow-sm flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-slate-900 flex items-center gap-2">
            <BarChart3 className="w-6 h-6 text-emerald-600" />
            Public Contractor Durability Scorecard &amp; Open Contracting
          </h1>
          <p className="text-sm text-slate-600 mt-1">
            Live SQL aggregations exclusively over Production records (`workspace_scope = &apos;PRODUCTION&apos;`).
          </p>
        </div>
        <div className="flex flex-wrap gap-2">
          <a
            href="/api/exports/ocds"
            target="_blank"
            rel="noreferrer"
            className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-lg bg-slate-900 text-white text-xs font-medium hover:bg-slate-800"
          >
            <Download className="w-4 h-4" />
            OCDS v1.1.5 JSON
          </a>
          <a
            href="/api/exports/oc4ids"
            target="_blank"
            rel="noreferrer"
            className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-lg bg-emerald-700 text-white text-xs font-medium hover:bg-emerald-600"
          >
            <Download className="w-4 h-4" />
            OC4IDS v0.9.5 JSON
          </a>
        </div>
      </div>

      {auditVerify && (
        <div
          className={`rounded-xl p-4 border flex items-center gap-3 text-sm ${
            auditVerify.valid
              ? 'bg-emerald-50 border-emerald-200 text-emerald-900'
              : 'bg-red-50 border-red-200 text-red-900'
          }`}
        >
          {auditVerify.valid ? <ShieldCheck className="w-5 h-5" /> : <AlertTriangle className="w-5 h-5" />}
          <div>
            <strong>Production SHA-256 Audit Chain:</strong> {auditVerify.message} ({auditVerify.totalEvents} event(s))
          </div>
        </div>
      )}

      {error && <div className="p-4 rounded-lg bg-red-50 border border-red-200 text-red-800 text-sm">{error}</div>}

      <div className="bg-white rounded-xl border border-slate-200 overflow-hidden shadow-sm">
        <div className="overflow-x-auto">
          <table className="w-full text-sm text-left">
            <thead className="bg-slate-50 text-slate-600 text-xs uppercase border-b border-slate-200">
              <tr>
                <th className="p-3">Contractor</th>
                <th className="p-3">Assets</th>
                <th className="p-3">Total km</th>
                <th className="p-3">Sanctioned INR</th>
                <th className="p-3">Verified DLP Defects</th>
                <th className="p-3">Defects / km</th>
                <th className="p-3">Defects / INR 1Cr</th>
                <th className="p-3">Avg Notice→Closure (d)</th>
                <th className="p-3">Repeat Rate %</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {rows.length === 0 ? (
                <tr>
                  <td colSpan={9} className="p-8 text-center text-slate-500">
                    Production registry is clean and awaiting certified asset onboarding.
                  </td>
                </tr>
              ) : (
                rows.map((r) => (
                  <tr key={r.contractorRegNo} className="hover:bg-slate-50">
                    <td className="p-3">
                      <div className="font-semibold text-slate-900">{r.contractorName}</div>
                      <div className="text-xs text-slate-500 font-mono">{r.contractorRegNo}</div>
                    </td>
                    <td className="p-3">{r.totalAssets}</td>
                    <td className="p-3">{Number(r.totalKm).toFixed(2)}</td>
                    <td className="p-3">INR {Number(r.totalSanctionedCostInr).toLocaleString()}</td>
                    <td className="p-3 font-semibold">{r.verifiedDlpDefects}</td>
                    <td className="p-3">{r.verifiedDefectsPerKm}</td>
                    <td className="p-3">{r.verifiedDefectsPerCroreInr}</td>
                    <td className="p-3">{r.avgNoticeToClosureDays}</td>
                    <td className="p-3">{r.repeatFailureRatePct}%</td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
}
