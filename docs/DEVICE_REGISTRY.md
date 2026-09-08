# Device registry

SubTrack maintains two intentionally separate concepts.

`account_devices` / `accountDevices` are installations signed into a user account. A stable random installation ID permits multiple devices per user. Records contain platform/model, OS/app version, locale/timezone, last authentication, optional FCM token and session status. Revocation clears the push token and blocks that installation session after server enforcement; it does not disable internet service.

`network_devices` / `networkDevices` are router-observed clients such as phones, laptops or CPE. Records may contain MAC/IP/hostname, traffic counters, connection state and whether data is simulated. These devices are controlled only through the router adapter.

Do not use advertising IDs, raw hardware identifiers, contacts, or unrelated telemetry. Mask identifiers in support output, retain only what operations need, and provide device-session review/revocation to the account holder and authorized staff.
