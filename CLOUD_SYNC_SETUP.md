# SubTrack BH Cloud Sync Setup

## Firebase console

1. Register Android apps `com.leo.subtrackbh` and `com.leo.subtrackbh.subscriber` in the same Firebase project.
2. Keep the refreshed `google-services.json` in each module root.
3. Add debug and release SHA-1/SHA-256 signing fingerprints to both Android app registrations.
4. Enable **Authentication > Google**. Anonymous authentication is no longer required after any legacy anonymous account has been linked.
5. Create the default Cloud Firestore database in production mode.
6. Publish the repository's [`firestore.rules`](firestore.rules) file in **Firestore > Rules**.
7. Do not enable App Check enforcement until the debug and production providers are included and verified.

## Administrator flow

- Only `leokmabuku@gmail.com` is accepted by the admin application.
- The first successful admin sync creates `businessDirectory/subtrackbh` and uses the Firebase UID as the business ID.
- If a legacy anonymous Firebase session exists, the application attempts to link it to the Google credential before syncing.
- Room remains the offline source of truth. WorkManager uploads pending records and downloads newer cloud records.

## Subscriber flow

1. In the admin app, edit a subscriber and enter the Google email they will use in the subscriber app.
2. Run **Settings > Cloud Sync > Sync Now**.
3. The subscriber chooses **Continue with Google** using that exact email.
4. The subscriber app reads only documents whose `subscriberEmail` matches the verified Firebase email.
5. The profile, payments, invoices, and receipts are cached in the subscriber app's Room database for offline viewing.
6. Support tickets are saved locally and submitted to the subscriber-owned Firestore path when online.

## Inactive subscribers

Changing a subscriber to `INACTIVE` archives the account rather than deleting it. The record stores the archive time, reason, administrator, and note. Archived accounts keep their full history, are read-only, and cannot receive new billing, subscription extensions, or downtime credits. Firestore rules deny document deletion.

## Notifications on Spark

Firebase Cloud Messaging token registration and message reception work on the Spark plan. The admin and subscriber apps register their device tokens under their business document. Messages can be tested from Firebase Console. Secure automatic or admin-triggered FCM sending requires a trusted backend; do not embed an FCM service-account key in an APK. Cloud Functions normally requires Blaze, so automated sending is intentionally not performed directly from either Android client.

## Verification

1. Sign into the admin app with `leokmabuku@gmail.com`.
2. Run a sync and confirm `businessDirectory/subtrackbh` exists.
3. Confirm data appears under `businesses/{adminUid}`.
4. Add a test subscriber Google email and sync again.
5. Sign into the subscriber app with that test account and confirm only that subscriber's history appears.
6. Archive the test subscriber and confirm billing controls are disabled while payment history remains.
7. Send a Firebase Console test notification to the stored device token.

## Troubleshooting

- `PERMISSION_DENIED`: publish `firestore.rules`, verify the signed-in email, and ensure Google reports it as verified.
- `No subscriber account is linked`: add the subscriber's exact Google email in the admin profile and sync.
- `Cloud directory is not initialized`: sign into the admin app and complete one successful sync.
- Google sign-in configuration error: add the build's SHA fingerprints, download refreshed JSON files, and rebuild.
- Empty subscriber history: run admin sync after upgrading so related documents receive `subscriberEmail` and `subscriberRemoteId` ownership fields.
