# Aswenna (අස්වැන්න · அறுவடை) — Sri Lankan Agricultural Marketplace

Direct two-way agricultural marketplace connecting Sri Lankan **Farmers** and **Buyers** with **Sinhala / Tamil / English** trilingual UI, responsive **Web + Mobile PWA** support, and defense-in-depth personal-data protection.

## Tech Stack
- **Backend:** Java 17 · Spring Boot 3.3 · Spring Security · Spring Data JPA · Flyway
- **Database:** PostgreSQL (Flyway migration in `backend/src/main/resources/db/migration/V1__init_schema.sql`)
- **Frontend:** React 18 · Vite 5 · Custom **Tailwind CSS** ("Harvest Green" design system, dark mode, low-bandwidth Lite mode, installable PWA)

---

## Core Marketplace & Added Enhancements
1. **Two-Way Trading (PDF §6):**
   - *Farmer → Buyer:* Farmers publish ready harvest stock, discover open buyer requirements, and send direct offers.
   - *Buyer → Farmer:* Buyers filter harvest across all 25 Sri Lankan districts, request extra photos/samples, and send purchase offers.
2. **Single-Farmer Order Rule & Atomic Stock Reservation (PDF §10–11):**
   - One order is strictly fulfilled by a single farmer (multiple farmers' harvests are never merged into one order).
   - Confirming an order locks the listing row (`PESSIMISTIC_WRITE`) and reserves stock from `available_qty`; cancelling restores it automatically.
3. **Price Negotiation Timeline (PDF §8):** Step-by-step counter-offer history (`Rs. 250 → 230 → 240 → Accepted`) with automatic expiry.
4. **Farmer-Declared Quality & Pre-Delivery Inspection (PDF §11):** Quality grades are clearly labelled *Farmer-declared* (never platform-verified), with one-click photo/sample inquiry presets and a pre-delivery inspection agreement flag.
5. **Value-Add Features:**
   - **3 Languages:** Sinhala (`සිං`), Tamil (`த`), and English (`EN`).
   - **Phone + 6-Digit OTP Verification** (email optional for farmers).
   - **Fair Price Insight Bar:** Real-time district & island average/min/max `Rs./kg`.
   - **Smart Match Engine:** Automatic crop + nearby-district match feed for both farmers and buyers.
   - **Nearby District Adjacency Network:** Groups counterparts into *Same City/Area*, *Your District*, and *Neighbouring Districts* without exposing private addresses.
   - **Post-Order Verified Ratings & Reviews**, **Saved Search Alerts**, **Low-Data Lite Mode** + client-side photo compression, and **Installable Mobile/Desktop PWA**.
   - **Admin Control Center:** 12 KPI cards, user suspension, listing moderation, report queue, dispute resolution, and immutable audit log.

---

## Security & Personal-Data Protection
- **Encryption at Rest:** Phone numbers, emails, and private street addresses are encrypted with **AES-256-GCM** before reaching PostgreSQL; lookups use **HMAC-SHA256 blind indexes**.
- **Contact Hiding by Default:** Public listings, buyer requirements, profiles, and nearby searches expose **only District and City/Area**. Phone contact unlocks **only** to the two parties of an accepted offer / active order.
- **Passwords & Auth:** **BCrypt (cost 12)**, brute-force account lockout, sliding-window rate limiting, short-lived **in-memory JWT** access tokens (never stored in `localStorage`), and rotating `HttpOnly; SameSite=Strict` refresh cookies with reuse theft detection.
- **IDOR & RBAC Enforcement:** Method-level `@PreAuthorize` plus strict resource ownership checks returning `404` to non-parties.
- **Safe Image Uploads:** Magic-byte validation (JPEG/PNG only), pixel & size caps, full decode + re-encode to clean JPEG (**stripping EXIF & GPS location metadata**), random UUID filenames outside the web root, and `nosniff` + strict CSP headers.
- **Sri Lanka PDPA Rights:** Mandatory consent at sign-up, full portable JSON data export (`GET /api/me/export`), and permanent account anonymization/erasure (`POST /api/me/delete`).

---

## Running With PostgreSQL

### 1. Start PostgreSQL
Using Docker Compose:
```powershell
docker compose up -d
```
Or create a database named `agrimarket` in your local PostgreSQL server and set `DB_URL`, `DB_USER`, and `DB_PASSWORD` (see `.env.example`).

### 2. Start Backend (Spring Boot)
```powershell
cd backend
mvn spring-boot:run
```
*(In `dev` profile, OTP codes are logged/shown in the UI banner for local testing without an SMS gateway. For production, copy `.env.example`, generate real secrets, and run with `SPRING_PROFILES_ACTIVE=prod`.)*

> **Zero-Setup Local Demo Option:** To try the full stack immediately with sample Sri Lankan harvest data before configuring PostgreSQL credentials, run with `SPRING_PROFILES_ACTIVE=dev,local,demo` (Demo Admin: `0770000000` / `Admin12345`; Sample Farmer: `0711000001` / `Demo12345`; Sample Buyer: `0772000001` / `Demo12345`).

### 3. Start Frontend (Vite + React + Tailwind CSS)
```powershell
cd frontend
npm install
npm run dev
```
Open `http://localhost:5173` on desktop or mobile browser.

---

## GitHub Auto-Sync (`https://github.com/Vimukthi1239/Aswenna-.git`)

Use `git-sync.ps1` (includes a pre-commit secret guard that blocks `.env`, database files, private keys, and tokens):

- **One-click commit & push now:**
  ```powershell
  .\git-sync.ps1
  # or with a custom commit message:
  .\git-sync.ps1 -Message "Added new feature"
  ```
- **Live Auto-Update Watcher (automatically commits & pushes saved changes every 45s):**
  ```powershell
  .\git-sync.ps1 -Watch
  ```

