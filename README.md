# CivicWarranty

Full-stack Public Infrastructure Warranty, Retention-Lock & Open-Contracting Platform combining real production infrastructure with a strictly isolated interactive Sandbox Tour (`/sandbox`).

## Quick Start

### 1. Start Backing Infrastructure (MySQL 8.0, MinIO, Mailpit)
```bash
docker compose up -d
```

### 2. Generate PKCS#12 Digital Signature Certificate (DSC)
```powershell
powershell -ExecutionPolicy Bypass -File scripts/generate-dsc-keystore.ps1
```

### 3. Configure Environment Variables
Copy `.env.example` to `.env` and populate `DB_*`, `JWT_SECRET` (min 32 chars), `S3_*`, `SMTP_*`, and `DSC_*`. Startup fails fast if required secrets or the PKCS#12 keystore are missing.

### 4. Run Backend (Spring Boot 3.3 + Java 17+ + Flyway)
```bash
cd backend
mvn spring-boot:run
```

### 5. Run Frontend (React 18 + TypeScript + Vite + Tailwind + Leaflet)
```bash
cd frontend
npm install
npm run dev
```

## Verification
- Backend tests (unit + Testcontainers MySQL 8.x spatial/isolation/signature/tamper suite):
  ```bash
  cd backend
  mvn test
  ```
- Frontend production build:
  ```bash
  cd frontend
  npm run build
  ```
