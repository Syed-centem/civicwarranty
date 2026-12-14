import { useEffect, useState } from 'react';
import {
  AlertTriangle,
  CheckCircle2,
  Download,
  FileCheck2,
  Lock,
  Mail,
  MapPin,
  RotateCcw,
  ShieldCheck,
  Trash2,
  UserCheck,
} from 'lucide-react';
import {
  apiFetch,
  AssetDto,
  AuditVerificationResult,
  PermitDto,
  TicketDto,
} from '../lib/api';
import { LeafletMap } from '../components/LeafletMap';
import { Lang, TRANSLATIONS } from '../i18n/translations';

interface SandboxSession {
  id: string;
  targetEmail: string;
  currentStep: number;
  activeRoleLens: string;
}

interface SandboxState {
  session: SandboxSession;
  assets: AssetDto[];
  permits: PermitDto[];
}

interface AuditEventRow {
  id: number;
  sequenceNo: number;
  entityType: string;
  action: string;
  actorRole: string;
  prevHash: string;
  eventHash: string;
  createdAt: string;
}

const STEPS = [
  { num: 1, title: '1. Spatial Deduplication (35m)', role: 'CITIZEN' },
  { num: 2, title: '2. Utility-Cut Attribution', role: 'ENGINEER' },
  { num: 3, title: '3. Freeze, Notice & OpenPDF', role: 'ENGINEER' },
  { num: 4, title: '4. 100m Repair Geofence Test', role: 'CONTRACTOR' },
  { num: 5, title: '5. PKCS#12 Sign-off & Tranche 2', role: 'AUDITOR' },
  { num: 6, title: '6. SHA-256 Audit Verification', role: 'AUDITOR' },
];

async function createSamplePhotoFile(label: string): Promise<File> {
  const canvas = document.createElement('canvas');
  canvas.width = 320;
  canvas.height = 180;
  const ctx = canvas.getContext('2d');
  if (ctx) {
    ctx.fillStyle = '#1e293b';
    ctx.fillRect(0, 0, 320, 180);
    ctx.fillStyle = '#f59e0b';
    ctx.font = 'bold 16px sans-serif';
    ctx.fillText(`CivicWarranty Sandbox Evidence`, 20, 60);
    ctx.fillStyle = '#f8fafc';
    ctx.font = '13px monospace';
    ctx.fillText(label, 20, 95);
    ctx.fillText(new Date().toISOString(), 20, 125);
  }
  const blob: Blob = await new Promise((resolve) =>
    canvas.toBlob((b) => resolve(b || new Blob(['sandbox-evidence'])), 'image/jpeg', 0.85)
  );
  return new File([blob], `${label.replace(/[^a-z0-9]/gi, '_')}.jpg`, { type: 'image/jpeg' });
}

export function SandboxTourPage({ lang }: { lang: Lang }) {
  const t = TRANSLATIONS[lang];
  const [sessionId, setSessionId] = useState<string | null>(() => localStorage.getItem('cw_sandbox_session_id'));
  const [targetEmail, setTargetEmail] = useState('sandbox-tour@civicwarranty.local');
  const [state, setState] = useState<SandboxState | null>(null);
  const [tickets, setTickets] = useState<TicketDto[]>([]);
  const [activeStep, setActiveStep] = useState(1);
  const [roleLens, setRoleLens] = useState('CITIZEN');
  const [auditVerify, setAuditVerify] = useState<AuditVerificationResult | null>(null);
  const [auditEvents, setAuditEvents] = useState<AuditEventRow[]>([]);
  const [customPhoto, setCustomPhoto] = useState<File | null>(null);
  const [log, setLog] = useState<string[]>([]);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  function addLog(msg: string) {
    setLog((prev) => [`[${new Date().toLocaleTimeString()}] ${msg}`, ...prev.slice(0, 14)]);
  }

  async function provisionNewSession(emailOverride?: string) {
    setBusy(true);
    setError(null);
    try {
      const s = await apiFetch<SandboxState>('/api/sandbox/sessions', {
        method: 'POST',
        body: JSON.stringify({ targetEmail: emailOverride || targetEmail }),
      });
      localStorage.setItem('cw_sandbox_session_id', s.session.id);
      setSessionId(s.session.id);
      setState(s);
      setActiveStep(1);
      setRoleLens('CITIZEN');
      setTickets([]);
      setAuditVerify(null);
      setAuditEvents([]);
      addLog(`Provisioned isolated sandbox session ${s.session.id} with sample road & drain assets.`);
    } catch (e) {
      setError((e as Error).message);
    } finally {
      setBusy(false);
    }
  }

  async function refreshSession(id: string) {
    try {
      const [s, tks] = await Promise.all([
        apiFetch<SandboxState>(`/api/sandbox/sessions/${id}`),
        apiFetch<TicketDto[]>(`/api/sandbox/sessions/${id}/tickets`),
      ]);
      setState(s);
      setTickets(tks);
      setActiveStep(s.session.currentStep);
      setRoleLens(s.session.activeRoleLens);
    } catch {
      await provisionNewSession();
    }
  }

  useEffect(() => {
    if (sessionId) {
      refreshSession(sessionId);
    } else {
      provisionNewSession();
    }
  }, []);

  async function selectStep(stepNum: number, role: string) {
    setActiveStep(stepNum);
    setRoleLens(role);
    if (sessionId) {
      await apiFetch(`/api/sandbox/sessions/${sessionId}/progress`, {
        method: 'PATCH',
        body: JSON.stringify({ currentStep: stepNum, activeRoleLens: role }),
      }).catch(() => {});
    }
  }

  async function submitSandboxDefect(lat: number, lng: number, title: string, desc: string, assetCode = 'SBX-RD-001') {
    if (!sessionId) return;
    setBusy(true);
    setError(null);
    try {
      const file = customPhoto || (await createSamplePhotoFile(title));
      const form = new FormData();
      form.append('assetCode', assetCode);
      form.append('lat', String(lat));
      form.append('lng', String(lng));
      form.append('accuracyMeters', '8');
      form.append('title', title);
      form.append('description', desc);
      form.append('languageCode', lang);
      form.append('reporterName', 'Sandbox Citizen');
      form.append('photo', file);

      const res = await apiFetch<{ deduplicated: boolean; confirmationCount: number; ticket: TicketDto }>(
        `/api/sandbox/sessions/${sessionId}/defects`,
        { method: 'POST', body: form }
      );
      addLog(
        res.deduplicated
          ? `SPATIAL DEDUP HIT: Merged into ${res.ticket.ticketCode} (confirmationCount=${res.confirmationCount}) within 35m!`
          : `Created parent defect ${res.ticket.ticketCode} at (${lat.toFixed(5)}, ${lng.toFixed(5)}) -> attribution=${res.ticket.attribution}`
      );
      await refreshSession(sessionId);
    } catch (e) {
      setError((e as Error).message);
    } finally {
      setBusy(false);
    }
  }

  const roadAsset = state?.assets.find((a) => a.assetCode === 'SBX-RD-001') || state?.assets[0];
  const primaryTicket = tickets.find((tk) => tk.assetId === roadAsset?.id) || tickets[0];

  async function runUtilityCheck() {
    if (!sessionId || !primaryTicket) return;
    setBusy(true);
    setError(null);
    try {
      const updated = await apiFetch<TicketDto>(
        `/api/sandbox/sessions/${sessionId}/tickets/${primaryTicket.id}/check-utility-overlap`,
        { method: 'POST' }
      );
      addLog(`Utility-cut spatial overlap check on ${updated.ticketCode}: ${updated.attribution}`);
      await refreshSession(sessionId);
    } catch (e) {
      setError((e as Error).message);
    } finally {
      setBusy(false);
    }
  }

  async function triggerFreezeAndNotice() {
    if (!sessionId || !primaryTicket) return;
    setBusy(true);
    setError(null);
    try {
      let tk = primaryTicket;
      if (tk.state === 'LOCKED') {
        tk = await apiFetch<TicketDto>(`/api/sandbox/sessions/${sessionId}/tickets/${tk.id}/freeze`, {
          method: 'POST',
        });
        addLog(`Retention FREEZE_ACTIVE triggered on ${tk.ticketCode}.`);
      }
      if (tk.state === 'FREEZE_ACTIVE') {
        tk = await apiFetch<TicketDto>(`/api/sandbox/sessions/${sessionId}/tickets/${tk.id}/notice`, {
          method: 'POST',
          body: JSON.stringify({ noticeWindowDays: 14 }),
        });
        addLog(`NOTICE_ISSUED dispatched to Mailpit ([SANDBOX] email) for ${tk.ticketCode}.`);
      }
      await refreshSession(sessionId);
    } catch (e) {
      setError((e as Error).message);
    } finally {
      setBusy(false);
    }
  }

  async function submitSandboxRepair(offsetMeters: number) {
    if (!sessionId || !primaryTicket) return;
    setBusy(true);
    setError(null);
    try {
      let tk = primaryTicket;
      if (tk.state === 'NOTICE_ISSUED') {
        tk = await apiFetch<TicketDto>(
          `/api/sandbox/sessions/${sessionId}/tickets/${tk.id}/joint-inspection`,
          { method: 'POST', body: JSON.stringify({ notes: 'Sandbox joint site inspection completed' }) }
        );
        addLog(`Logged JOINT_INSPECTION_LOGGED for ${tk.ticketCode}.`);
      }
      // 1 degree lat ~= 111,111 meters
      const repairLat = tk.lat + offsetMeters / 111111.0;
      const repairLng = tk.lng;
      const file = customPhoto || (await createSamplePhotoFile(`repair-${offsetMeters}m`));
      const form = new FormData();
      form.append('repairLat', String(repairLat));
      form.append('repairLng', String(repairLng));
      form.append('photo', file);

      const updated = await apiFetch<TicketDto>(
        `/api/sandbox/sessions/${sessionId}/tickets/${tk.id}/repair`,
        { method: 'POST', body: form }
      );
      addLog(`Accepted repair photo at ${offsetMeters}m offset -> state=${updated.state}`);
      await refreshSession(sessionId);
    } catch (e) {
      const msg = (e as Error).message;
      setError(msg);
      addLog(`Geofence check result (${offsetMeters}m): REJECTED — ${msg}`);
    } finally {
      setBusy(false);
    }
  }

  async function signOffAndReleaseTranche2() {
    if (!sessionId || !primaryTicket || !roadAsset) return;
    setBusy(true);
    setError(null);
    try {
      if (primaryTicket.state === 'REPAIR_SUBMITTED') {
        const verified = await apiFetch<TicketDto>(
          `/api/sandbox/sessions/${sessionId}/tickets/${primaryTicket.id}/verify`,
          { method: 'POST' }
        );
        addLog(
          `Verified repair with PKCS#12 DSC signature #${verified.dscSignatureId} -> state=${verified.state}`
        );
      }
      if (roadAsset.lockedRetentionInr > 0) {
        const form = new FormData();
        form.append(
          'payload',
          new Blob(
            [
              JSON.stringify({
                amountInr: roadAsset.lockedRetentionInr,
                gstReconciledInr: 900000,
                tdsReconciledInr: 900000,
                gstCertificateRef: 'GST-GSTR3B-SBX-2026',
                tdsCertificateRef: 'TDS-26AS-SBX-2026',
              }),
            ],
            { type: 'application/json' }
          )
        );
        await apiFetch(`/api/sandbox/sessions/${sessionId}/ledger/${roadAsset.id}/release-tranche2`, {
          method: 'POST',
          body: form,
        });
        addLog(`Released Tranche 2 (INR ${roadAsset.lockedRetentionInr}) with PKCS#12 DSC signature & GST/TDS reconciliation!`);
      }
      await refreshSession(sessionId);
    } catch (e) {
      setError((e as Error).message);
    } finally {
      setBusy(false);
    }
  }

  async function verifySandboxAuditChain() {
    if (!sessionId) return;
    setBusy(true);
    setError(null);
    try {
      const [res, events] = await Promise.all([
        apiFetch<AuditVerificationResult>(`/api/sandbox/sessions/${sessionId}/audit/verify`),
        apiFetch<AuditEventRow[]>(`/api/sandbox/sessions/${sessionId}/audit/events`),
      ]);
      setAuditVerify(res);
      setAuditEvents(events);
      addLog(`Audit verification: ${res.message}`);
    } catch (e) {
      setError((e as Error).message);
    } finally {
      setBusy(false);
    }
  }

  async function resetAndDeleteSession() {
    if (!sessionId) return;
    setBusy(true);
    try {
      await apiFetch(`/api/sandbox/sessions/${sessionId}`, { method: 'DELETE' });
      localStorage.removeItem('cw_sandbox_session_id');
      addLog(`Deleted sandbox session ${sessionId} and purged sandbox/${sessionId}/ MinIO objects.`);
      await provisionNewSession();
    } catch (e) {
      setError((e as Error).message);
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="space-y-6">
      {/* Persistent Sandbox Banner */}
      <div className="rounded-xl bg-amber-500 text-slate-950 px-5 py-3.5 shadow flex flex-wrap items-center justify-between gap-3 font-semibold">
        <div className="flex items-center gap-2">
          <AlertTriangle className="w-5 h-5" />
          <span>{t.sandboxBanner}</span>
          {sessionId && (
            <span className="ml-2 px-2 py-0.5 rounded bg-slate-950/15 font-mono text-xs">{sessionId}</span>
          )}
        </div>
        <div className="flex items-center gap-2">
          <input
            type="email"
            value={targetEmail}
            onChange={(e) => setTargetEmail(e.target.value)}
            className="px-2.5 py-1 rounded bg-white/90 text-xs font-normal text-slate-900 border border-amber-700/30"
            title="Sandbox Mailpit destination address"
          />
          <button
            onClick={resetAndDeleteSession}
            disabled={busy}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded bg-slate-900 text-white text-xs hover:bg-slate-800"
          >
            <Trash2 className="w-3.5 h-3.5" />
            Reset / Delete Sandbox Session
          </button>
        </div>
      </div>

      {/* Role-Lens & 6-Step Stepper */}
      <div className="bg-white rounded-xl border border-slate-200 p-4 shadow-sm space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="text-sm font-semibold text-slate-800 flex items-center gap-2">
            <UserCheck className="w-4 h-4 text-amber-600" />
            Active Role Lens:
            <div className="inline-flex rounded-lg border border-slate-200 overflow-hidden ml-1">
              {['CITIZEN', 'ENGINEER', 'CONTRACTOR', 'AUDITOR'].map((r) => (
                <button
                  key={r}
                  onClick={() => setRoleLens(r)}
                  className={`px-3 py-1 text-xs font-semibold ${
                    roleLens === r ? 'bg-slate-900 text-white' : 'bg-white text-slate-600 hover:bg-slate-50'
                  }`}
                >
                  {r}
                </button>
              ))}
            </div>
          </div>
          <label className="text-xs text-slate-600 flex items-center gap-2">
            Optional custom evidence photo:
            <input
              type="file"
              accept="image/*"
              onChange={(e) => setCustomPhoto(e.target.files?.[0] || null)}
              className="text-xs"
            />
          </label>
        </div>

        <div className="grid grid-cols-2 md:grid-cols-6 gap-2">
          {STEPS.map((s) => (
            <button
              key={s.num}
              onClick={() => selectStep(s.num, s.role)}
              className={`p-2.5 rounded-lg border text-left transition ${
                activeStep === s.num
                  ? 'border-amber-500 bg-amber-50 text-slate-900 shadow-sm'
                  : 'border-slate-200 hover:bg-slate-50 text-slate-600'
              }`}
            >
              <div className="text-[10px] font-bold uppercase text-amber-700">{s.role}</div>
              <div className="text-xs font-semibold mt-0.5">{s.title}</div>
            </button>
          ))}
        </div>
      </div>

      {error && (
        <div className="p-3.5 rounded-lg bg-red-50 border border-red-200 text-red-800 text-sm flex items-center gap-2">
          <AlertTriangle className="w-4 h-4 shrink-0" />
          {error}
        </div>
      )}

      <div className="grid lg:grid-cols-12 gap-6">
        <div className="lg:col-span-7 space-y-5">
          {/* Interactive Step Card */}
          <div className="bg-white rounded-xl border border-slate-200 p-6 shadow-sm space-y-4">
            {activeStep === 1 && (
              <>
                <h2 className="text-lg font-bold text-slate-900">
                  Step 1 (Citizen): Submit Two Nearby Monsoon Defects (&lt; 35m Deduplication)
                </h2>
                <p className="text-sm text-slate-600">
                  Submit two defect reports 12 meters apart on <code>SBX-RD-001</code>. MySQL 8{' '}
                  <code>ST_Distance_Sphere</code> merges the second report into the parent ticket and increments{' '}
                  <code>confirmationCount</code>.
                </p>
                <div className="flex flex-wrap gap-2">
                  <button
                    disabled={busy}
                    onClick={() =>
                      submitSandboxDefect(
                        12.9755,
                        77.608,
                        'Monsoon pothole near MG Road junction',
                        'Asphalt wearing coat stripped after heavy rain.'
                      )
                    }
                    className="px-4 py-2 rounded-lg bg-slate-900 text-white text-sm font-medium hover:bg-slate-800"
                  >
                    1A. Submit Citizen Report #1 (12.97550, 77.60800)
                  </button>
                  <button
                    disabled={busy}
                    onClick={() =>
                      submitSandboxDefect(
                        12.9756,
                        77.60805,
                        'Same pothole widening near curb',
                        'Second citizen confirming exact waterlogged pothole ~12m away.'
                      )
                    }
                    className="px-4 py-2 rounded-lg bg-amber-600 text-white text-sm font-medium hover:bg-amber-700"
                  >
                    1B. Submit Report #2 (~12m away → Deduplicate)
                  </button>
                </div>
              </>
            )}

            {activeStep === 2 && (
              <>
                <h2 className="text-lg font-bold text-slate-900">
                  Step 2 (Engineer): Utility-Cut Spatial Overlap Attribution
                </h2>
                <p className="text-sm text-slate-600">
                  Test spatial intersection against seeded BESCOM excavation permit{' '}
                  <code>UP-BESCOM-2026-44</code>. Road defect classifies as <code>CONTRACTOR_DLP</code>; a defect
                  inside the BESCOM permit box on <code>SBX-DR-002</code> classifies as <code>THIRD_PARTY_CUT</code>.
                </p>
                <div className="flex flex-wrap gap-2">
                  <button
                    disabled={busy || !primaryTicket}
                    onClick={runUtilityCheck}
                    className="px-4 py-2 rounded-lg bg-slate-900 text-white text-sm font-medium disabled:opacity-50"
                  >
                    Check Utility Overlap on Primary Ticket
                  </button>
                  <button
                    disabled={busy}
                    onClick={() =>
                      submitSandboxDefect(
                        12.9711,
                        77.6412,
                        'Utility trench subsidence on 100ft Drain',
                        'Trench edge collapse inside active BESCOM power trenching permit.',
                        'SBX-DR-002'
                      )
                    }
                    className="px-4 py-2 rounded-lg bg-amber-600 text-white text-sm font-medium"
                  >
                    Submit Drain Defect Inside BESCOM Permit (→ THIRD_PARTY_CUT)
                  </button>
                </div>
              </>
            )}

            {activeStep === 3 && (
              <>
                <h2 className="text-lg font-bold text-slate-900">
                  Step 3 (Engineer): Retention Freeze, Mailpit Email &amp; OpenPDF Notice
                </h2>
                <p className="text-sm text-slate-600">
                  Transition ticket <code>LOCKED → FREEZE_ACTIVE → NOTICE_ISSUED</code>, dispatch a real{' '}
                  <code>[SANDBOX]</code> email via SMTP to Mailpit, and download the OpenPDF formal defect notice.
                </p>
                <div className="flex flex-wrap gap-2">
                  <button
                    disabled={busy || !primaryTicket}
                    onClick={triggerFreezeAndNotice}
                    className="inline-flex items-center gap-1.5 px-4 py-2 rounded-lg bg-red-600 text-white text-sm font-medium hover:bg-red-700 disabled:opacity-50"
                  >
                    <Mail className="w-4 h-4" />
                    Freeze Retention &amp; Issue Notice
                  </button>
                  {primaryTicket && sessionId && (
                    <a
                      href={`/api/sandbox/sessions/${sessionId}/tickets/${primaryTicket.id}/notice.pdf`}
                      target="_blank"
                      rel="noreferrer"
                      className="inline-flex items-center gap-1.5 px-4 py-2 rounded-lg bg-slate-900 text-white text-sm font-medium hover:bg-slate-800"
                    >
                      <Download className="w-4 h-4" />
                      Download OpenPDF Defect Notice
                    </a>
                  )}
                </div>
              </>
            )}

            {activeStep === 4 && (
              <>
                <h2 className="text-lg font-bold text-slate-900">
                  Step 4 (Contractor): 100m Repair Geofence Enforcement
                </h2>
                <p className="text-sm text-slate-600">
                  First attempt a repair photo upload 250 meters away (rejected with HTTP 422), then upload valid
                  geo-tagged repair evidence 15 meters from the parent ticket.
                </p>
                <div className="flex flex-wrap gap-2">
                  <button
                    disabled={busy || !primaryTicket}
                    onClick={() => submitSandboxRepair(250)}
                    className="inline-flex items-center gap-1.5 px-4 py-2 rounded-lg bg-red-100 text-red-800 border border-red-300 text-sm font-medium disabled:opacity-50"
                  >
                    <MapPin className="w-4 h-4" />
                    4A. Test Upload at 250m (Expect Rejection)
                  </button>
                  <button
                    disabled={busy || !primaryTicket}
                    onClick={() => submitSandboxRepair(15)}
                    className="inline-flex items-center gap-1.5 px-4 py-2 rounded-lg bg-emerald-600 text-white text-sm font-medium hover:bg-emerald-700 disabled:opacity-50"
                  >
                    <CheckCircle2 className="w-4 h-4" />
                    4B. Submit Valid Repair at 15m
                  </button>
                </div>
              </>
            )}

            {activeStep === 5 && (
              <>
                <h2 className="text-lg font-bold text-slate-900">
                  Step 5 (Auditor): PKCS#12 X.509 Sign-off &amp; Tranche 2 Release
                </h2>
                <p className="text-sm text-slate-600">
                  Sign off the verified repair and release Tranche 2 retention with explicit GST/TDS certificate
                  reconciliation using the real PKCS#12 keystore (<code>SHA256withRSA</code>).
                </p>
                <button
                  disabled={busy || !primaryTicket}
                  onClick={signOffAndReleaseTranche2}
                  className="inline-flex items-center gap-1.5 px-4 py-2 rounded-lg bg-emerald-700 text-white text-sm font-medium hover:bg-emerald-800 disabled:opacity-50"
                >
                  <FileCheck2 className="w-4 h-4" />
                  Sign Repair &amp; Release Tranche 2 with PKCS#12 DSC
                </button>
              </>
            )}

            {activeStep === 6 && (
              <>
                <h2 className="text-lg font-bold text-slate-900">
                  Step 6 (Auditor): Live SHA-256 Hash-Chain Verification
                </h2>
                <p className="text-sm text-slate-600">
                  Recompute every chained <code>audit_events</code> row in this sandbox session from genesis hash to
                  latest mutation.
                </p>
                <button
                  disabled={busy}
                  onClick={verifySandboxAuditChain}
                  className="inline-flex items-center gap-1.5 px-4 py-2 rounded-lg bg-slate-900 text-white text-sm font-medium"
                >
                  <ShieldCheck className="w-4 h-4" />
                  Verify Sandbox SHA-256 Chain
                </button>
                {auditVerify && (
                  <div
                    className={`p-3 rounded-lg border text-sm ${
                      auditVerify.valid
                        ? 'bg-emerald-50 border-emerald-200 text-emerald-900'
                        : 'bg-red-50 border-red-200 text-red-900'
                    }`}
                  >
                    <strong>{auditVerify.valid ? 'VERIFIED INTACT:' : 'TAMPER DETECTED:'}</strong>{' '}
                    {auditVerify.message}
                  </div>
                )}
                {auditEvents.length > 0 && (
                  <div className="max-h-48 overflow-y-auto border border-slate-200 rounded-lg divide-y text-xs font-mono">
                    {auditEvents.map((ev) => (
                      <div key={ev.id} className="p-2 flex justify-between gap-2">
                        <span>
                          #{ev.sequenceNo} {ev.entityType} {ev.action}
                        </span>
                        <span className="text-slate-500 truncate max-w-[220px]">{ev.eventHash}</span>
                      </div>
                    ))}
                  </div>
                )}
              </>
            )}

            <div className="pt-2 flex justify-between border-t border-slate-100 text-xs">
              <button
                onClick={() => selectStep(Math.max(1, activeStep - 1), STEPS[Math.max(0, activeStep - 2)].role)}
                disabled={activeStep === 1}
                className="px-3 py-1.5 rounded border border-slate-300 disabled:opacity-40"
              >
                Previous Step
              </button>
              <button
                onClick={() => selectStep(Math.min(6, activeStep + 1), STEPS[Math.min(5, activeStep)].role)}
                disabled={activeStep === 6}
                className="px-3 py-1.5 rounded bg-slate-900 text-white disabled:opacity-40"
              >
                Next Step
              </button>
            </div>
          </div>

          {/* Live Sandbox State Table */}
          <div className="bg-white rounded-xl border border-slate-200 p-5 shadow-sm space-y-3">
            <div className="flex items-center justify-between">
              <h3 className="font-semibold text-slate-900 flex items-center gap-2">
                <Lock className="w-4 h-4 text-amber-600" />
                Sandbox Assets &amp; Tickets
              </h3>
              <button
                onClick={() => sessionId && refreshSession(sessionId)}
                className="text-xs text-slate-500 hover:text-slate-800 inline-flex items-center gap-1"
              >
                <RotateCcw className="w-3 h-3" /> Refresh
              </button>
            </div>

            {state?.assets.map((a) => (
              <div key={a.id} className="p-3 rounded-lg bg-slate-50 border border-slate-200 text-xs flex flex-wrap justify-between gap-2">
                <div>
                  <span className="font-mono font-bold text-slate-900">{a.assetCode}</span> — {a.name}
                </div>
                <div className="flex gap-3">
                  <span>Locked: <strong>INR {Number(a.lockedRetentionInr).toLocaleString()}</strong></span>
                  <span>Released T2: <strong>INR {Number(a.tranche2ReleasedInr).toLocaleString()}</strong></span>
                  <span className="px-2 py-0.5 rounded bg-slate-200 font-semibold">{a.retentionStatus}</span>
                </div>
              </div>
            ))}

            {tickets.map((tk) => (
              <div key={tk.id} className="p-3 rounded-lg border border-slate-200 text-xs flex flex-wrap justify-between gap-2">
                <div>
                  <span className="font-mono font-bold">{tk.ticketCode}</span> — {tk.title}
                </div>
                <div className="flex gap-2 items-center">
                  <span className="px-2 py-0.5 rounded bg-amber-100 text-amber-800 font-semibold">
                    Confirmations: {tk.confirmationCount}
                  </span>
                  <span className="px-2 py-0.5 rounded bg-slate-100 font-semibold">{tk.attribution}</span>
                  <span className="px-2 py-0.5 rounded bg-slate-900 text-white font-semibold">{tk.state}</span>
                </div>
              </div>
            ))}
          </div>
        </div>

        {/* Right Column: Live OSM Map + Activity Log */}
        <div className="lg:col-span-5 space-y-5">
          <div className="bg-white rounded-xl border border-slate-200 p-4 shadow-sm space-y-2">
            <h3 className="font-semibold text-slate-900 text-sm">Sandbox Spatial Map (SRID 4326)</h3>
            <LeafletMap
              center={[12.974, 77.62]}
              zoom={13}
              assets={state?.assets || []}
              permits={state?.permits || []}
              tickets={tickets}
              heightClass="h-80"
            />
          </div>

          <div className="bg-slate-900 text-slate-100 rounded-xl p-4 shadow-sm space-y-2">
            <h3 className="text-xs font-bold uppercase tracking-wider text-amber-400">
              Live Execution Trace
            </h3>
            <div className="space-y-1.5 text-xs font-mono max-h-60 overflow-y-auto">
              {log.length === 0 ? (
                <div className="text-slate-400">Trigger Step 1 to run real spatial &amp; crypto operations.</div>
              ) : (
                log.map((entry, idx) => <div key={idx}>{entry}</div>)
              )}
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
