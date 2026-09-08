# Authentication and authorization

Firebase Authentication is the identity provider. Supported entry points are verified email/password, Google, and Apple when configured. Password registration sends an email-verification message; password recovery uses Firebase reset email. The removed `1234` fallback must never be restored: offline PIN access works only when an administrator has persisted a salted subscriber PIN hash.

Authentication proves identity. Authorization is enforced separately in the Worker from Firebase custom claims or `businesses/{businessId}/userAccounts/{uid}`. Current roles are `OWNER`, `ADMIN`, `ACCOUNTANT`, `SUPPORT_AGENT`, and `SUBSCRIBER`. A subscriber sees business records only after `subscriberAccountLinks/{uid}` is `LINKED`; a matching email alone is retained only as a compatibility path for older synchronized data.

New users request a link using a verified email, phone, or invitation code. OWNER/ADMIN approval records the selected subscriber and audit reason. Account-device sessions can be revoked without changing router/network access.

Never put service-account keys, OAuth client secrets, signing keys, backend tokens, or provider credentials in Android resources, Vite variables, Git, or support messages. Public Firebase client configuration is not an authorization control; Firestore rules and the Worker remain mandatory.

Google Android setup and error-code-10 recovery are documented in `GOOGLE_SIGN_IN_SETUP.md`.
