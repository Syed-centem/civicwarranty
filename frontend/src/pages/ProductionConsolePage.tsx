import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  Building2,
  CheckCircle2,
  Download,
  FileSpreadsheet,
  KeyRound,
  LogOut,
  ShieldAlert,
  ShieldCheck,
  Upload,
} from 'lucide-react';
import {
  apiFetch,
  AssetDto,
  clearStoredAuth,
  getStoredAuth,
  PermitDto,
  setStoredAuth,
  TicketDto,
  UserSummary,
} from '../lib/api';

interface ContractTemplate {
  code: string;
  name: string;
  standardDlpMonths: number;
  performanceSecurityBufferDays: number;
  defaultNoticeWindowDays: number;
}

interface DeptGov {
  departmentCode: string;
  departmentName: string;
  governanceMode: 'ADVISORY_ALERT' | 'ENFORCED_LOCK';
}

export function ProductionConsolePage() {
  const [auth, setAuth] = useState<{ token: string | null; user: UserSummary | null }>(() => getStoredAuth());
  const [authMode, setAuthMode] = useState<'login' | 'register' | 'verify'>('login');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [fullName, setFullName] = useState('');
  const [role, setRole] = useState<'CITIZEN' | 'CONTRACTOR' | 'ENGINEER' | 'AUDITOR'>('ENGINEER');
  const [verifyToken, setVerifyToken] = useState('');

  const [templates, setTemplates] = useState<ContractTemplate[]>([]);
  const [governance, setGovernance] = useState<DeptGov[]>([]);
  const [assets, setAssets] = useState<AssetDto[]>([]);
  const [tickets, setTickets] = useState<TicketDto[]>([]);
  const [permits, setPermits] = useState<PermitDto[]>([]);
  const [pendingUsers, setPendingUsers] = useState<UserSummary[]>([]);
  const [tenderGeom, setTenderGeom] = useState(
    '{"type":"Polygon","coordinates":[[[77.604,12.974],[77.612,12.974],[77.612,12.976],[77.604,12.976],[77.604,12.974]]]}'
  );
  const [tenderResult, setTenderResult] = useState<string | null>(null);
  const [msg, setMsg] = useState<string | null>(null);
  const [err, setErr] = useState<string | null>(null);

  async function loadPublicRules() {
    const [tpls, govs] = await Promise.all([
      apiFetch<ContractTemplate[]>('/api/contracts/templates'),
      apiFetch<DeptGov[]>('/api/governance/departments'),
    ]);
    setTemplates(tpls);
    setGovernance(govs);
  }

  async function loadProtectedData(u: UserSummary) {
    try {
      const [a, t, p] = await Promise.all([
        apiFetch<AssetDto[]>('/api/assets'),
        apiFetch<TicketDto[]>('/api/tickets'),
        apiFetch<PermitDto[]>('/api/permits'),
      ]);
      setAssets(a);
      setTickets(t);
      setPermits(p);
      if (u.role === 'AUDITOR') {
        const pending = await apiFetch<UserSummary[]>('/api/admin/users/pending');
        setPendingUsers(pending);
      }
    } catch (e) {
      setErr((e as Error).message);
    }
  }

  useEffect(() => {
    loadPublicRules().catch(() => {});
    if (auth.user && auth.token) {
      loadProtectedData(auth.user);
    }
  }, [auth.token]);

  async function handleAuthSubmit(e: React.FormEvent) {
    e.preventDefault();
    setErr(null);
    setMsg(null);
    try {
      if (authMode === 'register') {
        const res = await apiFetch<{ message: string }>('/api/auth/register', {
          method: 'POST',
          body: JSON.stringify({ email, password, fullName, role }),
        });
        setMsg(res.message);
        setAuthMode('verify');
      } else if (authMode === 'verify') {
        await apiFetch('/api/auth/verify-email', {
          method: 'POST',
          body: JSON.stringify({ token: verifyToken }),
        });
        setMsg('Email verified. Elevated roles require Auditor approval before login.');
        setAuthMode('login');
      } else {
        const pair = await apiFetch<{ accessToken: string; refreshToken: string; user: UserSummary }>(
          '/api/auth/login',
          { method: 'POST', body: JSON.stringify({ email, password }) }
        );
        setStoredAuth(pair.accessToken, pair.refreshToken, pair.user);
        setAuth({ token: pair.accessToken, user: pair.user });
      }
    } catch (e) {
      setErr((e as Error).message);
    }
  }

  async function handleBulkUpload(type: 'csv' | 'json', file: File) {
    setErr(null);
    setMsg(null);
    const form = new FormData();
    form.append('file', file);
    try {
      const res = await apiFetch<{ importedCount: number; failedCount: number; errors: { rowNumber: number; message: string }[] }>(
        `/api/assets/import/${type}`,
        { method: 'POST', body: form }
      );
      setMsg(`Imported ${res.importedCount} asset(s), ${res.failedCount} error(s).`);
      if (res.errors.length > 0) {
        setErr(res.errors.map((x) => `Row ${x.rowNumber}: ${x.message}`).join(' | '));
      }
      if (auth.user) loadProtectedData(auth.user);
    } catch (e) {
      setErr((e as Error).message);
    }
  }

  async function toggleGovMode(dept: DeptGov) {
    const next = dept.governanceMode === 'ENFORCED_LOCK' ? 'ADVISORY_ALERT' : 'ENFORCED_LOCK';
    try {
      await apiFetch(`/api/governance/departments/${dept.departmentCode}`, {
        method: 'PUT',
        body: JSON.stringify({ governanceMode: next }),
      });
      await loadPublicRules();
    } catch (e) {
      setErr((e as Error).message);
    }
  }

  async function handleTenderCheck() {
    setErr(null);
    try {
      const res = await apiFetch<{ blockedByActiveDlp: boolean; conflictCount: number; conflicts: { assetCode: string; remainingDlpDays: number }[] }>(
        '/api/tenders/check-overlap',
        { method: 'POST', body: JSON.stringify({ proposedGeometryGeoJsonOrWkt: tenderGeom }) }
      );
      setTenderResult(
        res.blockedByActiveDlp
          ? `BLOCKED: Overlaps ${res.conflictCount} active DLP asset(s): ${res.conflicts
              .map((c) => `${c.assetCode} (${c.remainingDlpDays}d left)`)
              .join(', ')}`
          : 'CLEAR: Proposed tender geometry does not intersect any active Production DLP asset.'
      );
    } catch (e) {
      setErr((e as Error).message);
    }
  }

  return (
    <div className="space-y-6">
      <div className="bg-white rounded-xl border border-slate-200 p-6 shadow-sm flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-slate-900 flex items-center gap-2">
            <Building2 className="w-6 h-6 text-slate-800" />
            Production Municipal Console
          </h1>
          <p className="text-sm text-slate-600">
            Reads and writes strictly to <code>workspace_scope = &apos;PRODUCTION&apos;</code>. Starts clean with statutory contract rule baselines only.
          </p>
        </div>
        {auth.user && (
          <div className="flex items-center gap-3">
            <span className="px-3 py-1 rounded-full bg-slate-900 text-white text-xs font-semibold">
              {auth.user.fullName} ({auth.user.role})
            </span>
            <button
              onClick={() => {
                clearStoredAuth();
                setAuth({ token: null, user: null });
              }}
              className="inline-flex items-center gap-1 px-3 py-1.5 rounded-lg border border-slate-300 text-xs font-medium hover:bg-slate-50"
            >
              <LogOut className="w-3.5 h-3.5" /> Logout
            </button>
          </div>
        )}
      </div>

      {msg && <div className="p-3 rounded-lg bg-emerald-50 border border-emerald-200 text-emerald-800 text-sm">{msg}</div>}
      {err && <div className="p-3 rounded-lg bg-red-50 border border-red-200 text-red-800 text-sm">{err}</div>}

      {/* Statutory Templates & Governance Modes (Visible Reference) */}
      <div className="grid md:grid-cols-2 gap-6">
        <div className="bg-white rounded-xl border border-slate-200 p-5 space-y-3">
          <h2 className="font-semibold text-slate-900">Seeded Statutory Contract Rule Templates</h2>
          <div className="space-y-2 text-xs">
            {templates.map((t) => (
              <div key={t.code} className="p-2.5 rounded-lg bg-slate-50 border border-slate-200 flex justify-between">
                <div>
                  <div className="font-mono font-bold text-slate-900">{t.code}</div>
                  <div className="text-slate-600">{t.name}</div>
                </div>
                <div className="text-right text-slate-700">
                  <div>DLP: {t.standardDlpMonths} mo</div>
                  <div>Notice: {t.defaultNoticeWindowDays}d</div>
                </div>
              </div>
            ))}
          </div>
        </div>

        <div className="bg-white rounded-xl border border-slate-200 p-5 space-y-3">
          <h2 className="font-semibold text-slate-900">Department Governance Modes</h2>
          <div className="space-y-2 text-xs">
            {governance.map((g) => (
              <div key={g.departmentCode} className="p-2.5 rounded-lg bg-slate-50 border border-slate-200 flex items-center justify-between">
                <div>
                  <div className="font-semibold text-slate-900">{g.departmentName}</div>
                  <div className="font-mono text-slate-500">{g.departmentCode}</div>
                </div>
                <div className="flex items-center gap-2">
                  <span
                    className={`px-2 py-0.5 rounded font-semibold ${
                      g.governanceMode === 'ENFORCED_LOCK'
                        ? 'bg-emerald-100 text-emerald-800'
                        : 'bg-amber-100 text-amber-800'
                    }`}
                  >
                    {g.governanceMode}
                  </span>
                  {auth.user?.role === 'AUDITOR' && (
                    <button
                      onClick={() => toggleGovMode(g)}
                      className="px-2 py-1 rounded border border-slate-300 bg-white hover:bg-slate-100"
                    >
                      Switch
                    </button>
                  )}
                </div>
              </div>
            ))}
          </div>
        </div>
      </div>

      {!auth.user ? (
        <div className="bg-white rounded-xl border border-slate-200 p-6 max-w-md shadow-sm space-y-4">
          <div className="flex gap-2 border-b border-slate-200 pb-2 text-xs font-semibold">
            {(['login', 'register', 'verify'] as const).map((m) => (
              <button
                key={m}
                onClick={() => setAuthMode(m)}
                className={`px-3 py-1.5 rounded ${
                  authMode === m ? 'bg-slate-900 text-white' : 'text-slate-600 hover:bg-slate-100'
                }`}
              >
                {m.toUpperCase()}
              </button>
            ))}
          </div>
          <form onSubmit={handleAuthSubmit} className="space-y-3">
            {authMode === 'verify' ? (
              <input
                type="text"
                value={verifyToken}
                onChange={(e) => setVerifyToken(e.target.value)}
                placeholder="Paste email verification token"
                className="w-full px-3 py-2 rounded-lg border border-slate-300 text-sm"
                required
              />
            ) : (
              <>
                <input
                  type="email"
                  value={email}
                  onChange={(e) => setEmail(e.target.value)}
                  placeholder="Official email"
                  className="w-full px-3 py-2 rounded-lg border border-slate-300 text-sm"
                  required
                />
                <input
                  type="password"
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  placeholder="Password (min 8 chars)"
                  className="w-full px-3 py-2 rounded-lg border border-slate-300 text-sm"
                  required
                />
                {authMode === 'register' && (
                  <>
                    <input
                      type="text"
                      value={fullName}
                      onChange={(e) => setFullName(e.target.value)}
                      placeholder="Full name"
                      className="w-full px-3 py-2 rounded-lg border border-slate-300 text-sm"
                      required
                    />
                    <select
                      value={role}
                      onChange={(e) => setRole(e.target.value as typeof role)}
                      className="w-full px-3 py-2 rounded-lg border border-slate-300 text-sm"
                    >
                      <option value="CITIZEN">CITIZEN</option>
                      <option value="ENGINEER">ENGINEER (Auditor approval gated)</option>
                      <option value="CONTRACTOR">CONTRACTOR (Auditor approval gated)</option>
                      <option value="AUDITOR">AUDITOR (Auditor approval gated)</option>
                    </select>
                  </>
                )}
              </>
            )}
            <button
              type="submit"
              className="w-full inline-flex items-center justify-center gap-2 px-4 py-2 rounded-lg bg-slate-900 text-white text-sm font-medium"
            >
              <KeyRound className="w-4 h-4" />
              {authMode === 'login' ? 'Sign In' : authMode === 'register' ? 'Create Account' : 'Verify Token'}
            </button>
          </form>
        </div>
      ) : (
        <div className="space-y-6">
          {auth.user.role === 'AUDITOR' && pendingUsers.length > 0 && (
            <div className="bg-white rounded-xl border border-amber-200 p-5 space-y-2">
              <h3 className="font-semibold text-amber-900 flex items-center gap-2">
                <ShieldAlert className="w-4 h-4" /> Pending Elevated Role Approvals ({pendingUsers.length})
              </h3>
              {pendingUsers.map((u) => (
                <div key={u.id} className="flex items-center justify-between text-sm py-1 border-b border-slate-100">
                  <span>
                    {u.fullName} ({u.email}) — <strong>{u.role}</strong>
                  </span>
                  <button
                    onClick={async () => {
                      await apiFetch(`/api/admin/users/${u.id}/approve`, { method: 'POST' });
                      if (auth.user) loadProtectedData(auth.user);
                    }}
                    className="inline-flex items-center gap-1 px-3 py-1 rounded bg-emerald-600 text-white text-xs"
                  >
                    <CheckCircle2 className="w-3.5 h-3.5" /> Approve
                  </button>
                </div>
              ))}
            </div>
          )}

          {/* Bulk Asset Import & Templates */}
          <div className="bg-white rounded-xl border border-slate-200 p-5 space-y-4">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <h3 className="font-semibold text-slate-900 flex items-center gap-2">
                <FileSpreadsheet className="w-5 h-5 text-emerald-600" />
                Production Assets ({assets.length}) &amp; Bulk Import
              </h3>
              <div className="flex flex-wrap gap-2 text-xs">
                <a
                  href="/api/assets/import/template.csv"
                  className="inline-flex items-center gap-1 px-3 py-1.5 rounded border border-slate-300 hover:bg-slate-50"
                >
                  <Download className="w-3.5 h-3.5" /> CSV Template
                </a>
                <a
                  href="/api/assets/import/template.json"
                  className="inline-flex items-center gap-1 px-3 py-1.5 rounded border border-slate-300 hover:bg-slate-50"
                >
                  <Download className="w-3.5 h-3.5" /> JSON Template
                </a>
                <label className="inline-flex items-center gap-1 px-3 py-1.5 rounded bg-slate-900 text-white cursor-pointer">
                  <Upload className="w-3.5 h-3.5" /> Import CSV
                  <input
                    type="file"
                    accept=".csv"
                    className="hidden"
                    onChange={(e) => e.target.files?.[0] && handleBulkUpload('csv', e.target.files[0])}
                  />
                </label>
                <label className="inline-flex items-center gap-1 px-3 py-1.5 rounded bg-emerald-700 text-white cursor-pointer">
                  <Upload className="w-3.5 h-3.5" /> Import JSON
                  <input
                    type="file"
                    accept=".json"
                    className="hidden"
                    onChange={(e) => e.target.files?.[0] && handleBulkUpload('json', e.target.files[0])}
                  />
                </label>
              </div>
            </div>

            {assets.length === 0 ? (
              <p className="text-sm text-slate-500">
                No Production assets registered yet. Upload via CSV/JSON template or API.
              </p>
            ) : (
              <div className="space-y-2 text-xs">
                {assets.map((a) => (
                  <div key={a.id} className="p-2.5 rounded border border-slate-200 flex justify-between">
                    <Link to={`/assets/${a.assetCode}`} className="font-semibold text-amber-700 hover:underline">
                      {a.assetCode} — {a.name}
                    </Link>
                    <span>
                      Locked: INR {Number(a.lockedRetentionInr).toLocaleString()} | DLP: {a.workmanshipDlpExpiry}
                    </span>
                  </div>
                ))}
              </div>
            )}
          </div>

          {/* Double-Spend Tender Overlap Blocker */}
          <div className="bg-white rounded-xl border border-slate-200 p-5 space-y-3">
            <h3 className="font-semibold text-slate-900 flex items-center gap-2">
              <ShieldCheck className="w-5 h-5 text-amber-600" />
              Double-Spend Maintenance Tender Overlap Blocker
            </h3>
            <textarea
              rows={2}
              value={tenderGeom}
              onChange={(e) => setTenderGeom(e.target.value)}
              className="w-full px-3 py-2 rounded-lg border border-slate-300 font-mono text-xs"
            />
            <button
              onClick={handleTenderCheck}
              className="px-4 py-2 rounded-lg bg-slate-900 text-white text-xs font-medium"
            >
              Check Spatial Overlap Against Active Production DLP
            </button>
            {tenderResult && (
              <div className="p-3 rounded bg-slate-50 border border-slate-200 text-xs font-medium">{tenderResult}</div>
            )}
          </div>

          <div className="grid md:grid-cols-2 gap-6 text-xs">
            <div className="bg-white rounded-xl border border-slate-200 p-5">
              <h3 className="font-semibold text-slate-900 text-sm mb-2">Production Tickets ({tickets.length})</h3>
              {tickets.length === 0 ? (
                <p className="text-slate-500">Clean empty state — no tickets yet.</p>
              ) : (
                tickets.map((tk) => (
                  <div key={tk.id} className="py-1.5 border-b border-slate-100 flex justify-between">
                    <span>{tk.ticketCode}: {tk.title}</span>
                    <span className="font-semibold">{tk.state}</span>
                  </div>
                ))
              )}
            </div>
            <div className="bg-white rounded-xl border border-slate-200 p-5">
              <h3 className="font-semibold text-slate-900 text-sm mb-2">Utility Excavation Permits ({permits.length})</h3>
              {permits.length === 0 ? (
                <p className="text-slate-500">Clean empty state — no permits yet.</p>
              ) : (
                permits.map((p) => (
                  <div key={p.id} className="py-1.5 border-b border-slate-100 flex justify-between">
                    <span>{p.permitNumber}: {p.agencyName}</span>
                    <span>{p.utilityType}</span>
                  </div>
                ))
              )}
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
