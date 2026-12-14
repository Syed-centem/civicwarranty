import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import {
  ShieldCheck,
  Compass,
  QrCode,
  MapPin,
  BarChart3,
  Lock,
  FileCheck2,
  ArrowRight,
  Building2,
} from 'lucide-react';
import { apiFetch, AssetDto } from '../lib/api';
import { Lang, TRANSLATIONS } from '../i18n/translations';

interface LandingPageProps {
  lang: Lang;
}

export function LandingPage({ lang }: LandingPageProps) {
  const t = TRANSLATIONS[lang];
  const navigate = useNavigate();
  const [qrCodeInput, setQrCodeInput] = useState('');
  const [lat, setLat] = useState('12.9716');
  const [lng, setLng] = useState('77.5946');
  const [gpsAssets, setGpsAssets] = useState<AssetDto[] | null>(null);
  const [loadingTour, setLoadingTour] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function handleLaunchTour() {
    setLoadingTour(true);
    setError(null);
    try {
      const state = await apiFetch<{ session: { id: string } }>('/api/sandbox/sessions', {
        method: 'POST',
        body: JSON.stringify({}),
      });
      localStorage.setItem('cw_sandbox_session_id', state.session.id);
      navigate('/sandbox');
    } catch (e) {
      setError((e as Error).message);
    } finally {
      setLoadingTour(false);
    }
  }

  function handleQrLookup(e: React.FormEvent) {
    e.preventDefault();
    if (qrCodeInput.trim()) {
      navigate(`/assets/${encodeURIComponent(qrCodeInput.trim())}`);
    }
  }

  async function handleGpsLookup() {
    setError(null);
    try {
      const list = await apiFetch<AssetDto[]>(
        `/api/public/assets/lookup?lat=${encodeURIComponent(lat)}&lng=${encodeURIComponent(lng)}&radiusMeters=500`
      );
      setGpsAssets(list);
    } catch (e) {
      setError((e as Error).message);
    }
  }

  function useBrowserGps() {
    if (!navigator.geolocation) {
      setError('Browser Geolocation API unavailable');
      return;
    }
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        setLat(pos.coords.latitude.toFixed(6));
        setLng(pos.coords.longitude.toFixed(6));
      },
      (err) => setError(`Geolocation error: ${err.message}`),
      { enableHighAccuracy: true }
    );
  }

  return (
    <div className="space-y-10">
      <section className="rounded-2xl bg-gradient-to-br from-slate-900 via-slate-800 to-slate-900 text-white p-8 md:p-12 shadow-xl border border-slate-700">
        <div className="max-w-4xl space-y-5">
          <div className="inline-flex items-center gap-2 px-3 py-1 rounded-full bg-amber-500/20 border border-amber-400/30 text-amber-300 text-xs font-semibold tracking-wide uppercase">
            <ShieldCheck className="w-4 h-4" />
            CPWD GCC 2023 • PMGSY 5-Yr • EPC 10-Yr • FIDIC DNP
          </div>
          <h1 className="text-3xl md:text-5xl font-bold tracking-tight">{t.appName}</h1>
          <p className="text-slate-300 text-lg leading-relaxed">{t.tagline}</p>

          <div className="flex flex-wrap gap-3 pt-2">
            <button
              onClick={handleLaunchTour}
              disabled={loadingTour}
              className="inline-flex items-center gap-2 px-5 py-3 rounded-lg bg-amber-500 hover:bg-amber-400 text-slate-950 font-semibold shadow transition disabled:opacity-60"
            >
              <Compass className="w-5 h-5" />
              {loadingTour ? 'Provisioning Sandbox...' : t.launchTour}
              <ArrowRight className="w-4 h-4" />
            </button>

            <Link
              to="/console"
              className="inline-flex items-center gap-2 px-5 py-3 rounded-lg bg-white/10 hover:bg-white/20 text-white font-medium border border-white/20 transition"
            >
              <Building2 className="w-5 h-5" />
              {t.productionConsole}
            </Link>

            <Link
              to="/scorecard"
              className="inline-flex items-center gap-2 px-5 py-3 rounded-lg bg-emerald-600/20 hover:bg-emerald-600/30 text-emerald-200 font-medium border border-emerald-400/30 transition"
            >
              <BarChart3 className="w-5 h-5" />
              {t.scorecard}
            </Link>
          </div>
          {error && (
            <div className="mt-3 p-3 rounded-lg bg-red-900/50 border border-red-500/50 text-red-200 text-sm">
              {error}
            </div>
          )}
        </div>
      </section>

      <section className="grid md:grid-cols-2 gap-6">
        <div className="bg-white rounded-xl border border-slate-200 p-6 shadow-sm space-y-4">
          <div className="flex items-center gap-2 text-slate-800 font-semibold text-lg">
            <QrCode className="w-5 h-5 text-amber-600" />
            {t.qrLookup}
          </div>
          <p className="text-sm text-slate-600">
            Scan or enter a roadside plaque asset code to view live Production DLP expiry, locked retention balance, and report defects. (Production starts empty until assets are registered.)
          </p>
          <form onSubmit={handleQrLookup} className="flex gap-2">
            <input
              type="text"
              value={qrCodeInput}
              onChange={(e) => setQrCodeInput(e.target.value)}
              placeholder="e.g. RD-BLR-001"
              className="flex-1 px-3 py-2 rounded-lg border border-slate-300 text-sm focus:ring-2 focus:ring-amber-500 outline-none"
            />
            <button
              type="submit"
              className="px-4 py-2 rounded-lg bg-slate-900 hover:bg-slate-800 text-white text-sm font-medium"
            >
              Inspect Card
            </button>
          </form>
        </div>

        <div className="bg-white rounded-xl border border-slate-200 p-6 shadow-sm space-y-4">
          <div className="flex items-center gap-2 text-slate-800 font-semibold text-lg">
            <MapPin className="w-5 h-5 text-emerald-600" />
            {t.gpsLookup}
          </div>
          <div className="grid grid-cols-2 gap-2">
            <input
              type="text"
              value={lat}
              onChange={(e) => setLat(e.target.value)}
              placeholder="Latitude"
              className="px-3 py-2 rounded-lg border border-slate-300 text-sm"
            />
            <input
              type="text"
              value={lng}
              onChange={(e) => setLng(e.target.value)}
              placeholder="Longitude"
              className="px-3 py-2 rounded-lg border border-slate-300 text-sm"
            />
          </div>
          <div className="flex gap-2">
            <button
              type="button"
              onClick={useBrowserGps}
              className="px-3 py-2 rounded-lg border border-slate-300 hover:bg-slate-50 text-xs font-medium text-slate-700"
            >
              Use Device GPS
            </button>
            <button
              type="button"
              onClick={handleGpsLookup}
              className="px-4 py-2 rounded-lg bg-emerald-600 hover:bg-emerald-700 text-white text-sm font-medium"
            >
              Search Production Radius
            </button>
          </div>
          {gpsAssets && (
            <div className="pt-2 border-t border-slate-100 text-sm">
              {gpsAssets.length === 0 ? (
                <p className="text-slate-500 italic">
                  No Production assets registered near these coordinates yet. Try the Guided Sandbox Tour above to explore pre-seeded assets.
                </p>
              ) : (
                <ul className="space-y-1">
                  {gpsAssets.map((a) => (
                    <li key={a.id} className="flex items-center justify-between">
                      <Link to={`/assets/${a.assetCode}`} className="text-amber-700 font-medium hover:underline">
                        {a.assetCode} — {a.name}
                      </Link>
                      <span className="text-xs text-slate-500">{a.remainingDlpDays}d DLP left</span>
                    </li>
                  ))}
                </ul>
              )}
            </div>
          )}
        </div>
      </section>

      <section className="grid md:grid-cols-3 gap-5">
        <div className="bg-white rounded-xl border border-slate-200 p-5 space-y-2">
          <Lock className="w-6 h-6 text-slate-800" />
          <h3 className="font-semibold text-slate-900">Two-Tranche Retention Lock</h3>
          <p className="text-sm text-slate-600">
            5–10% RA bill deductions + Bank Guarantee tracking with 45/30-day expiry alerts and mandatory GST/TDS reconciliation.
          </p>
        </div>
        <div className="bg-white rounded-xl border border-slate-200 p-5 space-y-2">
          <MapPin className="w-6 h-6 text-amber-600" />
          <h3 className="font-semibold text-slate-900">Spatial Deduplication &amp; Geofencing</h3>
          <p className="text-sm text-slate-600">
            MySQL 8 SRID 4326 queries merge duplicate reports within 35m, detect utility-cut permits, and block repair proofs beyond 100m.
          </p>
        </div>
        <div className="bg-white rounded-xl border border-slate-200 p-5 space-y-2">
          <FileCheck2 className="w-6 h-6 text-emerald-600" />
          <h3 className="font-semibold text-slate-900">PKCS#12 DSC &amp; Tamper-Evident Audit</h3>
          <p className="text-sm text-slate-600">
            SHA256withRSA X.509 sign-offs, SHA-256 hash-chained audit logs, and live OCDS v1.1.5 / OC4IDS v0.9.5 open-contracting exports.
          </p>
        </div>
      </section>
    </div>
  );
}
