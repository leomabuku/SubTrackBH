# Router simulation

Staging uses `ROUTER_MODE=MOCK`. The web Network screen can switch the simulator online/offline and arm one failure or timeout. It can then issue a subscriber `BLOCK`/`RESTORE` command with a required reason.

The mock creates the same router-command record and platform audit event a real adapter would create. Successful block sets service policy/access to blocked; successful restore returns it to active/connected. Offline, failed and timed-out operations retain a pending service-policy state so the UI never pretends the physical action succeeded.

Every screen labels the mode `SIMULATED`. The simulator performs no network scan, RouterOS call, MAC action or real disconnection. Use it to verify support workflows, access banners, retries and audit history before hardware purchase.
