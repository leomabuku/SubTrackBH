# Manual ISP Operations Implementation Note

## Product mode

SubTrack BH is currently a manual mini ISP operations system. Admins record and confirm payments themselves. Live provider payment calls, automatic payment confirmation, MikroTik API calls, and automatic router disconnection/reconnection are intentionally postponed.

The backend mock payment routes are disabled by default. They return `503 Service Unavailable` unless the explicit development-only environment flag `SUBTRACK_PAYMENT_SANDBOX_ENABLED=true` is set.

## Setup Mode and Live Mode

- **Setup Mode** supports initial data cleanup and corrections.
- **Live Mode** requires a reason for sensitive workflows and records audit events where implemented.
- Confirmed payments are voided/reversed with a reason rather than hard-deleted.
- Downtime credits in Live Mode require a reason and create an audit entry.

## Expiry and payments

`SubscriberStatusPolicy` is the display/operations source of truth:

- `EXPIRED` when expiry is before today.
- `EXPIRING_SOON` from today through the configured three-day threshold.
- `ACTIVE` after the threshold.
- Suspended, manually disconnected, and inactive states override date-derived status.

For a manual renewal, an active future subscription extends from its existing expiry. An expired subscription extends from the payment date. Each payment stores its old and new expiry dates.

## Debug seed

Debug builds create **Leo Mabuku / 0770464736** only when that phone number is absent. The record uses the standard monthly package and is marked `DEBUG TEST DATA` in notes. Release builds do not run this seed action.

## Firebase

See `FIREBASE_INTEGRATION_GUIDE.md`. Room is the source of truth; Firestore provides authenticated, business-scoped backup/sync. `google-services.json` is local configuration and Firebase Admin/service-account secrets must never be committed or bundled.

## Subscriber Pulse UI

The admin dashboard follows the selected Subscriber Pulse direction in both light and dark mode: lifecycle metrics, three-day expiry focus, sync status, manual disconnection review, monthly collections, quick actions, and collapsible recent operations. Reusable components use lightweight `AnimatedVisibility`, `animateContentSize`, Material icons, and low-elevation surfaces suitable for small/low-end devices.

## Local verification

Use Android Studio's bundled JDK on this workstation:

```powershell
$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'
$env:Path="$env:JAVA_HOME\bin;$env:Path"
.\gradlew.bat :core:testDebugUnitTest :app:testDebugUnitTest
.\gradlew.bat :app:assembleDebug :subscriber-app:assembleDebug :backend:test
```
