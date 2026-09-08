# Router adapter contract

Internet control is a server-side adapter boundary. Commands contain subscriber identity, `BLOCK` or `RESTORE`, required reason, actor, idempotent command ID and expected access transition. Results are `SUCCEEDED`, `FAILED`, or `TIMED_OUT`; failures leave `BLOCK_PENDING` or `RESTORE_PENDING` for operator review.

`ROUTER_MODE=CONFIG_REQUIRED` is the production default. No MikroTik or physical router call is claimed. A future real adapter must keep credentials in Worker secrets, restrict management-network access, apply least-privilege router accounts, validate subscriber-to-router identity mapping, tolerate retries, expose structured health and retain an append-only command/audit trail.

Account-device revocation is not a router command. Network devices are stored separately from login installations. Blocking is an administrative access action and does not void invoices or payments. Billing pause is a distinct audited choice.

Before real enablement, test duplicate commands, already-blocked/restored subscribers, offline router, partial fleet failure, timeout/retry, credential rotation, rollback and manual reconciliation.
