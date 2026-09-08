# Payment Backend Architecture

```mermaid
flowchart LR
    A["Subscriber app"] -->|"Firebase ID token + invoice + MSISDN"| B["Ktor payment backend"]
    B --> C["MTN MoMo Collection"]
    B --> D["Airtel Money Collection"]
    C -->|"Callback notification"| B
    D -->|"Callback notification"| B
    B -->|"Authoritative status check"| C
    B -->|"Authoritative status check"| D
    B -->|"Atomic confirmed settlement"| E["Firestore payments, receipts, invoice, window"]
```

The callback never marks a payment successful by itself. It only causes the backend to query the provider. A live successful response is settled idempotently in Firestore. Sandbox success is retained as a test result and cannot alter accounting records.

Production additionally requires durable Firestore intent storage and the explicit production environment switch. Configuration and onboarding details are in `README.md` and `../docs/MOBILE_MONEY_ONBOARDING.md`.
