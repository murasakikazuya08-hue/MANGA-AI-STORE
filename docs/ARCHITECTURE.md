# MANGA AI STORE — Android Architecture

## 1. Scope
The first deliverable is an admin-only Android application. Windows desktop support is deferred.

## 2. Application layers
- UI: Jetpack Compose screens, navigation, reusable components, and the approved Dark Premium + Neon Cyan theme.
- Presentation: ViewModels and UI state; UI does not access the database directly.
- Domain: use cases and business rules for products, inventory, orders, finance, scanning, reporting, and synchronization.
- Data: repositories coordinating Room local storage and remote Supabase services.

## 3. Local-first data
Room / SQLite is the primary operational store so core workflows remain available offline. Repository interfaces isolate local and remote implementations.

## 4. Cloud services and synchronization
Supabase PostgreSQL is the planned remote database and Supabase Storage is the planned file store. WorkManager schedules synchronization and backup when connectivity is available.

Synchronization requirements:
- Use stable record identifiers and idempotency keys.
- Track pending local changes and their sync state.
- Retry transient failures with backoff.
- Detect and record conflicting edits rather than silently overwriting important business data.
- Keep stock and finance movement records append-only.
- Never package a Supabase service-role key in the Android application. Use appropriately scoped user authentication and server-side policies.

## 5. Time and money
- Persist timestamps in UTC.
- Display dates and times using Asia/Jakarta.
- Store monetary values as integer Rupiah amounts (or an explicitly defined exact decimal representation); avoid floating-point arithmetic for financial calculations.

## 6. Scanning
CameraX provides camera access. Google ML Kit barcode scanning is the planned recognition layer. Manual entry remains available when scanning fails. Duplicate detection and order matching occur before a scan is committed.

## 7. Reporting
Generate XLSX exports for receipts, inventory, finance, and marketplace reports. Exports should include generation time and the selected reporting period.

## 8. Security
- Admin authentication is required.
- Enforce authorization in backend policies, not only in the UI.
- Keep secrets out of source control and APK assets.
- Record important administrative and financial changes in an audit log.

## 9. Testing priorities
- Unit tests for pricing, stock, profit, and sync rules.
- Repository tests for offline and online transitions.
- UI tests for core admin flows.
- Device tests for camera permissions, barcode scanning, and background work.
- Recovery tests for interrupted sync and backup.

## 10. Delivery order
Build and validate the Android foundation and local database first, then core business workflows, then reporting, and finally cloud synchronization and release hardening.
