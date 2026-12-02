# Contributing to DocVault

Thank you for your interest in contributing to DocVault.

## Principles
- **Privacy First**: Never introduce network permissions, analytics, telemetry, or external AI APIs.
- **Minimalist UI**: Keep interfaces clean, accessible, and free of decorative clutter.
- **Testability**: Keep classification, naming, search, and cryptographic helpers pure and unit-tested.

## Workflow
1. Fork the repository and create a feature branch.
2. Ensure `gradle testDebugUnitTest assembleDebug` passes.
3. Submit a pull request describing the change and any privacy/security implications.
