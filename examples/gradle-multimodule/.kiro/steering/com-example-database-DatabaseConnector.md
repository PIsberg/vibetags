---
inclusion: fileMatch
fileMatchPattern: ["**/DatabaseConnector.java"]
---

<!-- VIBETAGS-START -->
# Amazon Kiro Steering: DatabaseConnector

## Security Audit Requirements
When modifying this element, audit for:
- SQL Injection
- Thread Safety issues

## PII / Privacy Guardrails
- **Rule**: Never log or expose runtime values of these elements.
- **Reason**: Database credential - never log or include in error messages
- **Applies to**: `DatabaseConnector.password`, `DatabaseConnector.username`
<!-- VIBETAGS-END -->
