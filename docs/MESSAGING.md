# Messaging

The v2 conversation model replaces one-way support-ticket assumptions while retaining legacy ticket compatibility during migration. A conversation has category, subject, priority, status, participant identity, latest preview and independent admin/subscriber unread counts. Messages retain sender UID/role, body, optional attachment metadata and timestamps.

Subscribers can create and review conversations; OWNER, ADMIN and SUPPORT_AGENT can review all, reply and resolve. The Worker checks conversation membership before reading or sending. A resolved conversation cannot accept a reply until explicitly reopened. All administrative resolution actions include an audit reason.

Attachments should be uploaded to restricted object storage using short-lived server authorization. Validate MIME type, size, filename and malware policy; never trust client paths. Push notifications are hints only and must not contain sensitive balances or tokens. The authenticated API remains the source of truth for message/read state.

Announcements support all/current/selected audiences. Terminated users retain account/support access where policy permits, but are excluded from billing reminders and active-service broadcasts.
