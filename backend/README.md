# SubTrack BH Backend Stub

This module is a placeholder for the future backend that will handle secure payment processing and webhooks.

## Security Rules
- **NEVER** store payment provider secret keys (MTN MoMo API Keys, Flutterwave Secret Keys, etc.) in the Android applications.
- All payment intents must be initiated from this backend.
- Webhooks must be received and verified by this backend before updating the database.

## Future API Endpoints
- `POST /payments/create-intent`: Creates a PaymentIntent and returns the checkout reference.
- `POST /payments/webhook`: Handles status updates from providers.
- `GET /payments/verify/{reference}`: Manually verify a transaction status.
- `POST /subscribers/auth`: Secure subscriber authentication.
