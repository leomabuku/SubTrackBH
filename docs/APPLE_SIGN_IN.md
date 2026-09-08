# Apple sign-in

The Android subscriber app and web portal contain a Firebase `apple.com` OAuth entry point. Production intentionally reports `CONFIG_REQUIRED` until the external Apple/Firebase setup is complete.

Required external work:

1. Enrol in the Apple Developer Program and create an App ID and Services ID.
2. Enable Sign in with Apple, configure the Firebase OAuth redirect domain, and create the Apple private key.
3. In Firebase Authentication, enable Apple and provide the Services ID, Team ID, Key ID and private key.
4. Add every deployed web domain to Apple return URLs and Firebase authorized domains.
5. Set `APPLE_AUTH_ENABLED=true` only after end-to-end tests pass.

The private key and generated client secret belong only in the Firebase/secret-management control plane. They must never be committed or exposed to either app. Test first-time consent, returning users, private relay email, cancelled consent, linked-account lookup, revoked credentials, and account deletion. Apple may supply the name only on first authorization; persist it then rather than expecting it later.
