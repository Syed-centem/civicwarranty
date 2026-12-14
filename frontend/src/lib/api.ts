export interface UserSummary {
  id: number;
  email: string;
  fullName: string;
  organization?: string;
  role: 'CITIZEN' | 'CONTRACTOR' | 'ENGINEER' | 'AUDITOR';
  emailVerified: boolean;
  approved: boolean;
}

export interface AssetDto {
  id: number;
  assetCode: string;
  name: string;
  assetType: string;
  departmentCode: string;
  governanceMode: 'ADVISORY_ALERT' | 'ENFORCED_LOCK';
  wardCode: string;
  zoneCode: string;
  contractorName: string;
  contractorRegNo: string;
  contractorEmail?: string | null;
  contractTemplateCode: string;
  sanctionedCostInr: number;
  lengthKm: number;
  geometry: GeoJSON.Geometry;
  centroidLat: number;
  centroidLng: number;
  completionCertObjectKey?: string;
  completionCertSha256?: string;
  certifiedCompletionDate: string;
  workmanshipDlpExpiry: string;
  remainingDlpDays: number;
  retentionRatePct: number;
  lockedRetentionInr: number;
  tranche1ReleasedInr: number;
  tranche2ReleasedInr: number;
  retentionStatus: string;
  workspaceScope: 'PRODUCTION' | 'SANDBOX';
}

export interface TicketDto {
  id: number;
  ticketCode: string;
  assetId: number;
  title: string;
  description: string;
  languageCode: string;
  lat: number;
  lng: number;
  gpsAccuracyMeters?: number;
  photoObjectKey?: string;
  photoSha256?: string;
  attribution: 'UNCLASSIFIED' | 'CONTRACTOR_DLP' | 'THIRD_PARTY_CUT';
  intersectingPermitId?: number | null;
  overrideReasonCode?: string | null;
  state:
    | 'LOCKED'
    | 'FREEZE_ACTIVE'
    | 'NOTICE_ISSUED'
    | 'JOINT_INSPECTION_LOGGED'
    | 'REPAIR_SUBMITTED'
    | 'VERIFIED_RELEASE'
    | 'ESCALATED_PENALTY';
  noticeWindowDays: number;
  noticeIssuedAt?: string;
  noticeDueAt?: string;
  jointInspectionNotes?: string;
  repairPhotoObjectKey?: string;
  repairPhotoSha256?: string;
  repairLat?: number;
  repairLng?: number;
  rectificationCostInr: number;
  confirmationCount: number;
  dscSignatureId?: number | null;
  workspaceScope: 'PRODUCTION' | 'SANDBOX';
  createdAt: string;
}

export interface PermitDto {
  id: number;
  permitNumber: string;
  agencyName: string;
  utilityType: string;
  geometry: GeoJSON.Geometry;
  validFrom: string;
  validTo: string;
  status: string;
}

export interface AuditVerificationResult {
  valid: boolean;
  totalEvents: number;
  brokenEventId?: number | null;
  message: string;
}

const TOKEN_KEY = 'cw_access_token';
const REFRESH_KEY = 'cw_refresh_token';
const USER_KEY = 'cw_user';

export function getStoredAuth(): { token: string | null; user: UserSummary | null } {
  const token = localStorage.getItem(TOKEN_KEY);
  const rawUser = localStorage.getItem(USER_KEY);
  return { token, user: rawUser ? JSON.parse(rawUser) : null };
}

export function setStoredAuth(accessToken: string, refreshToken: string, user: UserSummary) {
  localStorage.setItem(TOKEN_KEY, accessToken);
  localStorage.setItem(REFRESH_KEY, refreshToken);
  localStorage.setItem(USER_KEY, JSON.stringify(user));
}

export function clearStoredAuth() {
  localStorage.removeItem(TOKEN_KEY);
  localStorage.removeItem(REFRESH_KEY);
  localStorage.removeItem(USER_KEY);
}

export async function apiFetch<T>(url: string, options: RequestInit = {}): Promise<T> {
  const { token } = getStoredAuth();
  const headers = new Headers(options.headers || {});
  if (token && !headers.has('Authorization') && !url.startsWith('/api/sandbox') && !url.startsWith('/api/public')) {
    headers.set('Authorization', `Bearer ${token}`);
  }
  if (!(options.body instanceof FormData) && options.body && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json');
  }
  const res = await fetch(url, { ...options, headers });
  if (!res.ok) {
    let msg = `HTTP ${res.status}`;
    try {
      const err = await res.json();
      msg = err.error || err.message || msg;
    } catch {
      // keep status text
    }
    throw new Error(msg);
  }
  if (res.status === 204) {
    return undefined as T;
  }
  return res.json() as Promise<T>;
}
