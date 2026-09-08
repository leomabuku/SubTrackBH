# Production checklist

Production is intentionally fail-closed. Complete every applicable item before release.

- Run Android unit/build checks with Android Studio's bundled JDK 17 and run device migration/UI tests.
- Run Worker type generation, typecheck, tests and production dry-run; run web tests/build.
- Configure Firebase Auth providers, authorized domains, email templates, App Check where appropriate, Firestore/Storage rules and least-privilege service identity.
- Register both Android package names and all debug, release and Play App Signing SHA-1/SHA-256 certificates.
- Configure the exact production web CORS origin; never use `*` with authenticated requests.
- Store Firebase service account, backend token, provider keys and router credentials as secrets; rotate any value ever exposed.
- Keep payment and router modes `CONFIG_REQUIRED` until certified real adapters pass sandbox, webhook, idempotency, reconciliation and failure tests.
- Confirm sandbox data cannot alter production financial collections.
- Verify account linking/RBAC, revoked sessions, terminated accounts and audit access.
- Create and restore-test a complete backup before the first operating-period rollover.
- Verify privacy policy, retention, support/escalation, structured logs, alerts and rollback procedure.
- Review PDFs, sequential document numbering, void watermarking and immutable historical snapshots.

External blockers are provider merchant approval/credentials, Apple Developer configuration, production domain/DNS, and physical router access. The repository does not contain or fabricate them.
