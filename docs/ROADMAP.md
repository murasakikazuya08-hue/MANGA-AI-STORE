# MANGA AI STORE — Roadmap

## Product direction
Build an admin-only Android application for managing the MANGA AI STORE business. The first release targets Android; a Windows desktop edition is deferred until the Android app is ready.

## Locked product decisions
- App name: MANGA AI STORE
- Interface language: Indonesian
- Currency: IDR (Rupiah)
- Visual theme: Dark Premium with light-blue neon/cyan accents
- Operating model: offline-first, with automatic synchronization and backup when online

## Android MVP workstreams
1. Project foundation: Kotlin, Jetpack Compose, navigation, theme, and secure admin sign-in.
2. Dashboard: product, stock, sales, orders, finance, and marketplace summaries.
3. Catalog: product images, SKU, category, cost price, and selling price.
4. Inventory: stock in/out, warehouses, suppliers, movement history, and low-stock alerts.
5. Orders and shipping: order records, shipping status, and shipment-label scanning.
6. Scanner: barcode/QR scanning, manual fallback, duplicate detection, order matching, and scan archive.
7. Finance: income, expenses, capital, marketplace and shipping fees, and gross/net profit.
8. Marketplace tracker: manual listing statuses for Shopee, TikTok Shop, and other channels.
9. Reports: XLSX exports for receipts, inventory, finance, and marketplace reports.
10. Data reliability: local database, sync queue, conflict handling, audit history, and cloud backup.

## Planned technical foundation
- Kotlin + Jetpack Compose
- Room / SQLite for local storage
- Supabase PostgreSQL and Storage as the planned cloud backend
- WorkManager for background synchronization and backup
- CameraX + Google ML Kit for barcode/QR scanning
- XLSX report generation

## Delivery sequence
- Phase 1: repository and Android project foundation
- Phase 2: local database and core catalog/inventory flows
- Phase 3: dashboard, orders, scanner, and finance
- Phase 4: reports and marketplace tracking
- Phase 5: secure cloud synchronization, backup, and testing
- Phase 6: release candidate APK and Android device testing

## Important implementation constraints
- Never embed Supabase service-role secrets in the APK.
- Store timestamps in UTC and display them in Asia/Jakarta time.
- Make sync operations idempotent and handle conflicts explicitly.
- Keep stock and finance movement history append-only.
- Marketplace API integration is conditional on official support and authorization; manual status tracking comes first.

## Scope boundary
Windows desktop support is a later phase and is not part of the initial Android delivery.
