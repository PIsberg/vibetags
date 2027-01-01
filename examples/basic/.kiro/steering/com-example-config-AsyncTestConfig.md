---
inclusion: fileMatch
fileMatchPattern: ["**/AsyncTestConfig.java"]
---

<!-- VIBETAGS-START -->
# Amazon Kiro Steering: AsyncTestConfig

## Immutable Type
- **Rule**: This type is immutable. Never introduce non-final fields, setters, or mutating methods.
- **Note**: Used by every test runner; safe to share across threads without copies.
<!-- VIBETAGS-END -->
