---
inclusion: fileMatch
fileMatchPattern: ["**/OldPaymentApi.java"]
---

<!-- VIBETAGS-START -->
# Amazon Kiro Steering: OldPaymentApi

## Deprecated — Migrate Callers
- **Replaced by**: com.example.payment.PaymentProcessor
- **Migration**: Switch callers to PaymentProcessor.charge(). The new API uses Money instead of double.
- **Deadline**: v2.0 (2026-Q4)
<!-- VIBETAGS-END -->
