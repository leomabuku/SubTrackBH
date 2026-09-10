# Firebase deployment

SubTrack BH uses Firebase project `subtrackbh-b22f2`, Hosting site `subtrackbh-b22f2`, Storage bucket `subtrackbh-b22f2.firebasestorage.app`, and the named Firestore database `subtrackbh`.

The database ID is significant: this project has no `(default)` Firestore database. Both Android applications select `subtrackbh` explicitly, the Cloudflare Worker receives `FIRESTORE_DATABASE_ID=subtrackbh`, and `firebase.json` deploys rules to that same database.

Deploy from the repository root:

```powershell
cd web-app
npm.cmd ci
npm.cmd test
npm.cmd run build
cd ..
firebase deploy --only firestore:rules,storage,hosting --project subtrackbh-b22f2
```

The ignored `web-app/.env.local` contains only public Firebase browser configuration plus the Worker URL and business document ID. Never add service-account credentials, OAuth secrets, signing keys, provider credentials, or subscriber backups to a `VITE_` value or to Git.

Cloud Storage is not used by the current Android or web application paths. Firebase requires this project to upgrade from Spark before Storage can be initialized, so direct bucket access remains fail-closed and the Storage rules are ready but not yet released. A future attachment feature should use short-lived server-authorized URLs; do not make the bucket generally readable as a workaround.

The initial owner bootstrap consists of:

- `businesses/{ownerUid}/userAccounts/{ownerUid}` with role `OWNER`.
- `businessDirectory/subtrackbh` pointing to `{ownerUid}`.
- The parent `businesses/{ownerUid}` document containing the business identity and current schema metadata.

Creating or changing owner/admin records is a security-sensitive action. Verify the Firebase Auth UID and account email in the console before saving it. Subsequent role and subscriber-link changes should go through the authenticated platform administration flow.
