# SubTrack BH

SubTrack BH is a Kotlin/Jetpack Compose Android workspace for managing boarding-house internet subscriptions. The workspace now separates the business/admin experience from the subscriber experience:

- `app/`: Admin app, displayed as **SubTrack BH Admin**.
- `subscriber-app/`: Separate subscriber APK, displayed as **SubTrack BH**.
- `core/`: Shared Android library for common models/utilities already used by the workspace.
- `backend/`: Ktor backend preparation module for future payment-provider/webhook work.
- `web/`: **Web platform** (Next.js) — admin dashboard, subscriber portal, and the
  DPO Pay by Network payment integration (MTN MoMo, Airtel Money, Zamtel, cards).
  See [web/README.md](web/README.md).
- `firebase/`: Firestore collection and security-rule guidance.

> **Project status:** Active development. Payment-provider integrations are placeholders and must not be used to confirm real payments.

## Technology

- Kotlin 2.1 and Jetpack Compose
- Room for local persistence
- Firebase Authentication, Firestore, Storage, Analytics, and Cloud Messaging
- WorkManager for background sync and reminders
- Ktor backend preparation module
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
|-- backend/         Ktor backend preparation module
|-- web/             Next.js web platform + payment gateway integration
|-- firebase/        Firebase model and integration guidance
|-- tools/           Local audit and validation utilities
`-- docs/            Extended project documentation
```

## Admin App

The admin app remains the local source-of-truth business app. It keeps subscriber, room, plan, payment, expense, subscription-window, allocation, reminder, report, backup, PDF, Firebase sync, and WorkManager behavior, and adds a professional accounting layer.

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

- Login by phone and PIN.
- Force PIN change when required.
- View account status, plan, balance, invoices, receipts, payments, notifications, downtime credits, and support history.
- Submit support tickets, payment-proof placeholders, reconnection requests, and device-change requests.
- Show payment instructions and a Pay Now placeholder for future backend-backed payments.

Build the subscriber app:

```powershell
.\gradlew.bat :subscriber-app:assembleDebug
```

## Database

Room remains the local source of truth. Firebase is the remote service layer for auth, Firestore sync, files, notifications, and future backend integration. The admin database was expanded with accounting, closing, reconciliation, support-ticket, asset, and payment-integration preparation tables. Migrations use guarded SQL additions so existing installations can move forward without data loss.

## Security

PIN hashing now uses salted hashes for new values while preserving legacy verification where needed. Production subscriber login no longer uses the old fallback PIN; fallback behavior is limited to debug/dev builds. Admin and subscriber login flows include failed-attempt lockout state.

## Payments

Real provider payments are intentionally not implemented in the Android apps. The Android apps may create draft/mock payment intents, but provider secrets, webhook verification, transaction confirmation, and receipt finalization after provider confirmation must happen in the backend.

Mock backend payment routes are disabled unless the development-only `SUBTRACK_PAYMENT_SANDBOX_ENABLED=true` flag is set. The production app continues to use manual admin-confirmed payments.

Useful docs:

- `ARCHITECTURE.md`
- `ACCOUNTING_MODEL.md`
- `SUBSCRIBER_APP_SPLIT.md`
- `PAYMENT_INTEGRATION_READINESS.md`
- `MIGRATION_NOTES.md`
- `FIREBASE_INTEGRATION_GUIDE.md`
- `MANUAL_ISP_IMPLEMENTATION_NOTE.md`

## Data and security

The repository must contain source code and non-sensitive documentation only. Local database backups, financial audit exports, Firebase configuration, credentials, and signing keys are ignored. Review [FIREBASE_INTEGRATION_GUIDE.md](FIREBASE_INTEGRATION_GUIDE.md) before enabling cloud sync.

## Contributing

Before opening a change, run the unit tests and build both Android apps. Keep financial state transitions auditable, prefer reversal/void workflows to destructive deletion, and never add real subscriber information to fixtures or screenshots.

## License

No open-source license has been granted yet. All rights are reserved by the project owner.
