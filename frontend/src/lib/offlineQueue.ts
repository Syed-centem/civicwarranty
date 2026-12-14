const DB_NAME = 'civicwarranty-offline-db';
const DB_VERSION = 1;
const STORE_NAME = 'defectQueue';

export interface QueuedDefectReport {
  id: string;
  endpoint: string;
  assetCode?: string;
  lat: number;
  lng: number;
  accuracyMeters: number;
  title: string;
  description: string;
  languageCode: string;
  reporterName?: string;
  photoBlob?: Blob;
  photoFilename?: string;
  clientSha256?: string;
  capturedAt: string;
}

function openDb(): Promise<IDBDatabase> {
  return new Promise((resolve, reject) => {
    const req = indexedDB.open(DB_NAME, DB_VERSION);
    req.onupgradeneeded = () => {
      const db = req.result;
      if (!db.objectStoreNames.contains(STORE_NAME)) {
        db.createObjectStore(STORE_NAME, { keyPath: 'id' });
      }
    };
    req.onsuccess = () => resolve(req.result);
    req.onerror = () => reject(req.error);
  });
}

export async function computeSha256Hex(blob: Blob): Promise<string> {
  const buf = await blob.arrayBuffer();
  const hashBuffer = await crypto.subtle.digest('SHA-256', buf);
  const bytes = new Uint8Array(hashBuffer);
  return Array.from(bytes)
    .map((b) => b.toString(16).padStart(2, '0'))
    .join('');
}

export async function enqueueDefectReport(
  report: Omit<QueuedDefectReport, 'id' | 'clientSha256' | 'capturedAt'>
): Promise<QueuedDefectReport> {
  const clientSha256 = report.photoBlob ? await computeSha256Hex(report.photoBlob) : undefined;
  const item: QueuedDefectReport = {
    ...report,
    id: crypto.randomUUID(),
    clientSha256,
    capturedAt: new Date().toISOString(),
  };
  const db = await openDb();
  await new Promise<void>((resolve, reject) => {
    const tx = db.transaction(STORE_NAME, 'readwrite');
    tx.objectStore(STORE_NAME).put(item);
    tx.oncomplete = () => resolve();
    tx.onerror = () => reject(tx.error);
  });
  return item;
}

export async function listQueuedDefects(): Promise<QueuedDefectReport[]> {
  const db = await openDb();
  return new Promise((resolve, reject) => {
    const tx = db.transaction(STORE_NAME, 'readonly');
    const req = tx.objectStore(STORE_NAME).getAll();
    req.onsuccess = () => resolve(req.result || []);
    req.onerror = () => reject(req.error);
  });
}

export async function removeQueuedDefect(id: string): Promise<void> {
  const db = await openDb();
  await new Promise<void>((resolve, reject) => {
    const tx = db.transaction(STORE_NAME, 'readwrite');
    tx.objectStore(STORE_NAME).delete(id);
    tx.oncomplete = () => resolve();
    tx.onerror = () => reject(tx.error);
  });
}

export async function syncOfflineQueue(): Promise<{ synced: number; failed: number }> {
  if (!navigator.onLine) {
    return { synced: 0, failed: 0 };
  }
  const items = await listQueuedDefects();
  let synced = 0;
  let failed = 0;
  for (const item of items) {
    try {
      const form = new FormData();
      if (item.assetCode) form.append('assetCode', item.assetCode);
      form.append('lat', String(item.lat));
      form.append('lng', String(item.lng));
      form.append('accuracyMeters', String(item.accuracyMeters));
      form.append('title', item.title);
      form.append('description', item.description);
      form.append('languageCode', item.languageCode);
      if (item.reporterName) form.append('reporterName', item.reporterName);
      if (item.clientSha256) form.append('clientSha256', item.clientSha256);
      if (item.photoBlob) {
        form.append('photo', item.photoBlob, item.photoFilename || 'offline-defect.jpg');
      }
      const res = await fetch(item.endpoint, { method: 'POST', body: form });
      if (res.ok) {
        await removeQueuedDefect(item.id);
        synced++;
      } else {
        failed++;
      }
    } catch {
      failed++;
    }
  }
  return { synced, failed };
}
