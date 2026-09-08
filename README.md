# SubTrack BH

SubTrack BH is a Kotlin/Jetpack Compose Android workspace for managing boarding-house internet subscriptions. The workspace now separates the business/admin experience from the subscriber experience:

- `app/`: Admin app, displayed as **SubTrack BH Admin**.
- `subscriber-app/`: Separate subscriber APK, displayed as **SubTrack BH**.
- `core/`: Shared Android library for common models/utilities already used by the workspace.
- `cloudflare-worker/`: deployed Cloudflare payment backend for MTN MoMo and Airtel Money.
- `web-app/`: responsive React portal for administrators and subscribers.
- `backend/`: legacy Ktor payment backend retained temporarily as a rollback option.
- `firebase/`: Firestore collection and security-rule guidance.

> **Project status:** SubTrack 2.0 is implemented with production-shaped mock payment/router adapters. Diagnostics remain fail-closed until approved real credentials are configured.

## Technology

- Kotlin 2.1 and Jetpack Compose
- Room for local persistence
- Firebase Authentication, Firestore, Storage, Analytics, and Cloud Messaging
- WorkManager for background sync and reminders
- Cloudflare Workers payment backend
- Gradle 8.x with Java 17

## Getting Started

### Prerequisites

- Android Studio with Android SDK 35
- JDK 17 (recommended) or a compatible JDK supported by the Android Gradle Plugin
- A Firebase project with Android apps registered for the admin and subscriber application IDs

### Firebase configuration

Firebase configuration files are intentionally excluded from version control. Download each app's `google-services.json` from the Firebase console and place it at:

```text
app/google-services.json
subscriber-app/google-services.json
```

Never commit service-account keys, OAuth client secrets, production exports, or subscriber data.

### Build and test

From the repository root on Windows:

```powershell
.\gradlew.bat test
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :subscriber-app:assembleDebug
```

On macOS or Linux, replace `.\gradlew.bat` with `./gradlew`.

Debug APKs are written beneath each Android module's `build/outputs/apk/debug/` directory.

## Project Structure

```text
SubTrackBH/
|-- app/             Admin Android application
|-- subscriber-app/  Subscriber Android application
|-- core/            Shared Android library and domain rules
|-- cloudflare-worker/ Cloudflare payment backend (active)
|-- backend/         Legacy Ktor rollback backend
|-- firebase/        Firebase model and integration guidance
|-- tools/           Local audit and validation utilities
`-- docs/            Extended project documentation
```

## Admin App

The admin app is an offline-capable operational client. Room is its local cache and transaction store; the Cloudflare Worker is authoritative for privileged cloud commands, account links, provider settlement, router actions, messaging and operating-period rollover.

Admin responsibilities:

- Manage subscribers, rooms, plans, devices, payments, expenses, reminders, templates, reports, backups, and sync.
- Generate invoices before confirmed payments.
- Generate receipt records only for confirmed payments.
- Maintain chart of accounts and immutable accounting transactions.
- Use reversal/void workflows instead of destructive deletion for financial records.
- Review reconciliation, daily closing, monthly closing, assets, support tickets, and payment-readiness records.

Build the admin app:

```powershell
.\gradlew.bat :app:assembleDebug
```

On Windows, use Android Studio's bundled JDK 17/21 runtime. JDK 26 currently fails Android's `jlink` transform.

## Subscriber App

The subscriber app is a separate APK under `subscriber-app/` with application id `com.leo.subtrackbh.subscriber`. It has no admin dashboard, no admin PIN, no reports, no backup/restore, and no financial write controls.

Subscriber responsibilities:

- Sign in with verified email/password, Google, Apple (when configured), or an administrator-issued offline PIN.
- Force PIN change when required.
- View account status, plan, balance, invoices, receipts, payments, notifications, downtime credits, and support history.
- Submit support conversations and retain historical service/account access when blocked or terminated.
- Start sandbox/real-capability-gated payment intents for MTN MoMo, Airtel Money, Zamtel Money, or bank card.

Build the subscriber app:

```powershell
.\gradlew.bat :subscriber-app:assembleDebug
```

## Web portal

Configure public Firebase values and the Worker URL from `web-app/.env.example`, then run `npm install`, `npm test`, and `npm run build` in `web-app/`. Never place secrets in `VITE_` variables.

## Database

Room schema 14 is the offline cache and atomic local accounting store. Firebase/Worker records are the shared cloud authority. Additive migrations preserve existing history; complete backups include every application table and a checksum.

## Security

PIN hashing uses salted hashes for new values while preserving legacy hash verification where needed. The hard-coded subscriber fallback PIN has been removed from every build.

## Payments

The subscriber app is connected to the Cloudflare Worker payment backend for MTN MADAPI Payments V1 and Airtel Money Collection. Provider credentials, callback processing, independent status verification, and Firestore settlement remain server-side. The legacy MTN MoMo Open API adapter remains available only as a fallback.

Live collection remains disabled until provider approval, server secrets, low-value UAT verification, and `SUBTRACK_PAYMENT_PRODUCTION_ENABLED=true` are all configured. See `docs/CLOUDFLARE_PAYMENT_BACKEND.md` and `docs/MOBILE_MONEY_ONBOARDING.md`.

Useful docs:

- `ARCHITECTURE.md`
- `ACCOUNTING_MODEL.md`
- `SUBSCRIBER_APP_SPLIT.md`
- `PAYMENT_INTEGRATION_READINESS.md`
- `docs/MOBILE_MONEY_ONBOARDING.md`
- `docs/ARCHITECTURE_V2.md`
- `docs/AUTHENTICATION.md`
- `docs/WEB_APP.md`
- `docs/PRODUCTION_CHECKLIST.md`
- `MIGRATION_NOTES.md`
- `FIREBASE_INTEGRATION_GUIDE.md`
- `MANUAL_ISP_IMPLEMENTATION_NOTE.md`

## Data and security

The repository must contain source code and non-sensitive documentation only. Local database backups, financial audit exports, Firebase configuration, credentials, and signing keys are ignored. Review [FIREBASE_INTEGRATION_GUIDE.md](FIREBASE_INTEGRATION_GUIDE.md) before enabling cloud sync.

## Contributing

Before opening a change, run the unit tests and build both Android apps. Keep financial state transitions auditable, prefer reversal/void workflows to destructive deletion, and never add real subscriber information to fixtures or screenshots.

## License

No open-source license has been granted yet. All rights are reserved by the project owner.
