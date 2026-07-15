# Security Policy

## Reporting a vulnerability

Please report security issues privately to the repository owner through GitHub rather than opening a public issue. Include the affected component, reproduction steps, and potential impact.

## Sensitive files

Do not commit Firebase configuration, service-account credentials, OAuth client secrets, signing keys, subscriber exports, database backups, or financial audit data. If a secret is committed accidentally, revoke or rotate it immediately; removing it from a later commit is not sufficient.

## Payment boundary

The Android applications must not store provider secrets or independently mark provider payments as confirmed. Webhook verification and final payment confirmation belong in a trusted backend.
