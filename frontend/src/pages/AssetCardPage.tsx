import { useEffect, useState } from 'react';
import { useParams } from 'react-router-dom';
import { QRCodeSVG } from 'qrcode.react';
import { Mic, MicOff, Camera, WifiOff, RefreshCw, Printer, MapPin, ShieldAlert } from 'lucide-react';
import { apiFetch, AssetDto, TicketDto } from '../lib/api';
import { LeafletMap } from '../components/LeafletMap';
import {
  computeSha256Hex,
  enqueueDefectReport,
  listQueuedDefects,
  QueuedDefectReport,
  syncOfflineQueue,
} from '../lib/offlineQueue';
import { Lang, TRANSLATIONS } from '../i18n/translations';

interface AssetCardPageProps {
  lang: Lang;
}

export function AssetCardPage({ lang }: AssetCardPageProps) {
  const t = TRANSLATIONS[lang];
  const { assetCode = '' } = useParams();
  const [asset, setAsset] = useState<AssetDto | null>(null);
  const [tickets, setTickets] = useState<TicketDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [statusMsg, setStatusMsg] = useState<string | null>(null);

  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [lat, setLat] = useState<number>(12.9716);
  const [lng, setLng] = useState<number>(77.5946);
  const [accuracy, setAccuracy] = useState<number>(12);
  const [photo, setPhoto] = useState<File | null>(null);
  const [listening, setListening] = useState(false);
  const [queued, setQueued] = useState<QueuedDefectReport[]>([]);

  async function loadAssetAndQueue() {
    setLoading(true);
    setError(null);
    try {
      const a = await apiFetch<AssetDto>(`/api/public/assets/${encodeURIComponent(assetCode)}`);
      setAsset(a);
      setLat(a.centroidLat);
      setLng(a.centroidLng);
      const tks = await apiFetch<TicketDto[]>(`/api/public/assets/${encodeURIComponent(assetCode)}/tickets`);
      setTickets(tks);
    } catch (e) {
      setError((e as Error).message);
    } finally {
      setLoading(false);
    }
    setQueued(await listQueuedDefects());
  }

  useEffect(() => {
    loadAssetAndQueue();
    const onOnline = async () => {
      const res = await syncOfflineQueue();
      if (res.synced > 0) {
        setStatusMsg(`Auto-synced ${res.synced} offline report(s) from IndexedDB.`);
        loadAssetAndQueue();
      }
    };
    window.addEventListener('online', onOnline);
    return () => window.removeEventListener('online', onOnline);
  }, [assetCode]);

  function captureGps() {
    if (!navigator.geolocation) return;
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        setLat(pos.coords.latitude);
        setLng(pos.coords.longitude);
        setAccuracy(Math.round(pos.coords.accuracy));
      },
      (err) => setError(`GPS capture failed: ${err.message}`),
      { enableHighAccuracy: true }
    );
  }

  function toggleVoiceToText() {
    const SpeechRec =
      (window as unknown as { SpeechRecognition?: new () => SpeechRecognition; webkitSpeechRecognition?: new () => SpeechRecognition })
        .SpeechRecognition ||
      (window as unknown as { webkitSpeechRecognition?: new () => SpeechRecognition }).webkitSpeechRecognition;
    if (!SpeechRec) {
      setError('Web Speech API not supported in this browser.');
      return;
    }
    const rec = new SpeechRec();
    rec.lang = lang === 'hi' ? 'hi-IN' : lang === 'kn' ? 'kn-IN' : 'en-IN';
    rec.interimResults = false;
    rec.onstart = () => setListening(true);
    rec.onend = () => setListening(false);
    rec.onresult = (evt: SpeechRecognitionEvent) => {
      const transcript = evt.results[0][0].transcript;
      setDescription((prev) => (prev ? `${prev} ${transcript}` : transcript));
    };
    rec.start();
  }

  async function handleSubmit(forceOffline: boolean) {
    setError(null);
    setStatusMsg(null);
    if (!title.trim() || !description.trim()) {
      setError('Title and description are required.');
      return;
    }
    if (forceOffline || !navigator.onLine) {
      await enqueueDefectReport({
        endpoint: '/api/public/defects',
        assetCode,
        lat,
        lng,
        accuracyMeters: accuracy,
        title,
        description,
        languageCode: lang,
        photoBlob: photo || undefined,
        photoFilename: photo?.name,
      });
      setQueued(await listQueuedDefects());
      setStatusMsg('Saved offline in IndexedDB with Web Crypto SHA-256 hash. Will auto-sync when online.');
      setTitle('');
      setDescription('');
      setPhoto(null);
      return;
    }

    try {
      const form = new FormData();
      form.append('assetCode', assetCode);
      form.append('lat', String(lat));
      form.append('lng', String(lng));
      form.append('accuracyMeters', String(accuracy));
      form.append('title', title);
      form.append('description', description);
      form.append('languageCode', lang);
      if (photo) {
        const sha = await computeSha256Hex(photo);
        form.append('clientSha256', sha);
        form.append('photo', photo);
      }
      const res = await apiFetch<{ deduplicated: boolean; confirmationCount: number; ticket: TicketDto }>(
        '/api/public/defects',
        { method: 'POST', body: form }
      );
      setStatusMsg(
        res.deduplicated
          ? `${t.dedupSuccess} (${res.ticket.ticketCode}, confirmations: ${res.confirmationCount})`
          : `${t.newTicketCreated} (${res.ticket.ticketCode})`
      );
      setTitle('');
      setDescription('');
      setPhoto(null);
      loadAssetAndQueue();
    } catch (e) {
      setError((e as Error).message);
    }
  }

  async function handleManualSync() {
    const res = await syncOfflineQueue();
    setQueued(await listQueuedDefects());
    setStatusMsg(`Synced ${res.synced} queued item(s); ${res.failed} failed.`);
    if (res.synced > 0) loadAssetAndQueue();
  }

  if (loading) return <div className="p-8 text-slate-600">Loading public QR asset card...</div>;
  if (!asset) {
    return (
      <div className="bg-white border border-slate-200 rounded-xl p-8 space-y-3">
        <div className="flex items-center gap-2 text-amber-700 font-semibold">
          <ShieldAlert className="w-5 h-5" />
          Production Asset Not Found: {assetCode}
        </div>
        <p className="text-sm text-slate-600">{error || 'This asset code is not registered in Production.'}</p>
      </div>
    );
  }

  const cardUrl = `${window.location.origin}/assets/${asset.assetCode}`;

  return (
    <div className="space-y-6">
      <div className="bg-white rounded-xl border border-slate-200 p-6 shadow-sm flex flex-col md:flex-row justify-between gap-6">
        <div className="space-y-3 flex-1">
          <div className="flex items-center gap-2">
            <span className="px-2.5 py-0.5 rounded bg-slate-900 text-white text-xs font-mono">
              {asset.assetCode}
            </span>
            <span className="px-2.5 py-0.5 rounded bg-amber-100 text-amber-800 text-xs font-semibold">
              {asset.contractTemplateCode}
            </span>
            <span className="px-2.5 py-0.5 rounded bg-emerald-100 text-emerald-800 text-xs font-semibold">
              {asset.retentionStatus}
            </span>
          </div>
          <h1 className="text-2xl font-bold text-slate-900">{asset.name}</h1>
          <div className="grid grid-cols-2 md:grid-cols-3 gap-4 pt-2 text-sm">
            <div>
              <div className="text-slate-500 text-xs">{t.contractor}</div>
              <div className="font-semibold">{asset.contractorName}</div>
              <div className="text-xs text-slate-500">{asset.contractorRegNo}</div>
            </div>
            <div>
              <div className="text-slate-500 text-xs">{t.sanctionedCost}</div>
              <div className="font-semibold">INR {Number(asset.sanctionedCostInr).toLocaleString()}</div>
            </div>
            <div>
              <div className="text-slate-500 text-xs">{t.completionDate}</div>
              <div className="font-semibold">{asset.certifiedCompletionDate}</div>
            </div>
            <div>
              <div className="text-slate-500 text-xs">{t.remainingDlp}</div>
              <div className="font-semibold text-amber-700">{asset.remainingDlpDays} days (until {asset.workmanshipDlpExpiry})</div>
            </div>
            <div>
              <div className="text-slate-500 text-xs">{t.lockedRetention}</div>
              <div className="font-semibold text-emerald-700">INR {Number(asset.lockedRetentionInr).toLocaleString()}</div>
            </div>
            <div>
              <div className="text-slate-500 text-xs">Ward / Zone</div>
              <div className="font-semibold">{asset.wardCode} / {asset.zoneCode}</div>
            </div>
          </div>
        </div>

        <div className="flex flex-col items-center justify-center border border-slate-200 rounded-xl p-4 bg-slate-50 min-w-[200px]">
          <QRCodeSVG value={cardUrl} size={136} />
          <div className="text-[11px] font-mono text-slate-600 mt-2">{asset.assetCode}</div>
          <button
            onClick={() => window.print()}
            className="no-print mt-3 inline-flex items-center gap-1.5 px-3 py-1.5 rounded bg-slate-900 text-white text-xs font-medium"
          >
            <Printer className="w-3.5 h-3.5" />
            {t.printQrCard}
          </button>
        </div>
      </div>

      <div className="grid lg:grid-cols-2 gap-6 no-print">
        <div className="bg-white rounded-xl border border-slate-200 p-5 space-y-4">
          <h2 className="font-semibold text-slate-900">Asset Segment &amp; Reported Defects Map</h2>
          <LeafletMap
            center={[asset.centroidLat, asset.centroidLng]}
            assets={[asset]}
            tickets={tickets}
            pickedPoint={[lat, lng]}
            onMapClick={(newLat, newLng) => {
              setLat(newLat);
              setLng(newLng);
            }}
          />
          <p className="text-xs text-slate-500">
            Click anywhere on the map or use GPS to pinpoint the defect coordinate ({lat.toFixed(6)}, {lng.toFixed(6)}).
          </p>
        </div>

        <div className="bg-white rounded-xl border border-slate-200 p-5 space-y-4">
          <div className="flex items-center justify-between">
            <h2 className="font-semibold text-slate-900">{t.reportDefect}</h2>
            {queued.length > 0 && (
              <button
                onClick={handleManualSync}
                className="inline-flex items-center gap-1 px-2.5 py-1 rounded bg-amber-100 text-amber-800 text-xs font-medium"
              >
                <RefreshCw className="w-3.5 h-3.5" />
                {t.syncQueue} ({queued.length})
              </button>
            )}
          </div>

          <input
            type="text"
            value={title}
            onChange={(e) => setTitle(e.target.value)}
            placeholder={t.defectTitle}
            className="w-full px-3 py-2 rounded-lg border border-slate-300 text-sm"
          />

          <div className="space-y-2">
            <textarea
              rows={3}
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              placeholder={t.defectDesc}
              className="w-full px-3 py-2 rounded-lg border border-slate-300 text-sm"
            />
            <div className="flex flex-wrap gap-2">
              <button
                type="button"
                onClick={toggleVoiceToText}
                className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg border border-slate-300 text-xs font-medium hover:bg-slate-50"
              >
                {listening ? <MicOff className="w-3.5 h-3.5 text-red-600" /> : <Mic className="w-3.5 h-3.5 text-amber-600" />}
                {listening ? t.listening : t.voiceInput}
              </button>
              <button
                type="button"
                onClick={captureGps}
                className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg border border-slate-300 text-xs font-medium hover:bg-slate-50"
              >
                <MapPin className="w-3.5 h-3.5 text-emerald-600" />
                {t.captureLocation}
              </button>
            </div>
          </div>

          <label className="block text-xs font-medium text-slate-700">
            <span className="inline-flex items-center gap-1 mb-1">
              <Camera className="w-4 h-4" />
              {t.uploadPhoto}
            </span>
            <input
              type="file"
              accept="image/*"
              capture="environment"
              onChange={(e) => setPhoto(e.target.files?.[0] || null)}
              className="block w-full text-xs text-slate-600 file:mr-3 file:py-1.5 file:px-3 file:rounded file:border-0 file:bg-slate-100 file:text-slate-700"
            />
          </label>

          <div className="flex flex-wrap gap-2 pt-1">
            <button
              type="button"
              onClick={() => handleSubmit(false)}
              className="px-4 py-2 rounded-lg bg-slate-900 hover:bg-slate-800 text-white text-sm font-medium"
            >
              {t.submitReport}
            </button>
            <button
              type="button"
              onClick={() => handleSubmit(true)}
              className="inline-flex items-center gap-1.5 px-4 py-2 rounded-lg border border-slate-300 hover:bg-slate-50 text-slate-700 text-sm font-medium"
            >
              <WifiOff className="w-4 h-4" />
              {t.queueOffline}
            </button>
          </div>

          {statusMsg && <div className="p-3 rounded-lg bg-emerald-50 border border-emerald-200 text-emerald-800 text-xs">{statusMsg}</div>}
          {error && <div className="p-3 rounded-lg bg-red-50 border border-red-200 text-red-800 text-xs">{error}</div>}
        </div>
      </div>

      <div className="bg-white rounded-xl border border-slate-200 p-5 space-y-3 no-print">
        <h2 className="font-semibold text-slate-900">Recorded Public Defect Tickets ({tickets.length})</h2>
        {tickets.length === 0 ? (
          <p className="text-sm text-slate-500">No defect tickets reported for this asset.</p>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-sm text-left">
              <thead className="bg-slate-50 text-slate-600 text-xs uppercase">
                <tr>
                  <th className="p-2.5">Code</th>
                  <th className="p-2.5">Summary</th>
                  <th className="p-2.5">Attribution</th>
                  <th className="p-2.5">State</th>
                  <th className="p-2.5">Confirmations</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {tickets.map((tk) => (
                  <tr key={tk.id}>
                    <td className="p-2.5 font-mono text-xs">{tk.ticketCode}</td>
                    <td className="p-2.5">{tk.title}</td>
                    <td className="p-2.5 text-xs">{tk.attribution}</td>
                    <td className="p-2.5 text-xs font-semibold">{tk.state}</td>
                    <td className="p-2.5">{tk.confirmationCount}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  );
}
