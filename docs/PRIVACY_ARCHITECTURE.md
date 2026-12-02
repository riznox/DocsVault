# Privacy & Security Architecture

## Core Guarantees
1. **OS-Enforced Offline Isolation**: `AndroidManifest.xml` explicitly removes `android.permission.INTERNET` and `android.permission.ACCESS_NETWORK_STATE` using `tools:node="remove"`.
2. **No Cloud Auto-Backup**: `android:allowBackup="false"`, `android:fullBackupContent="false"`, and `data_extraction_rules.xml` exclude all app files, databases, and preferences from OS cloud backup and device transfer.
3. **Zero Broad Storage Permissions**: Photo and PDF imports use Android's system Photo Picker and Document Picker. Camera permission is requested only when the user explicitly selects camera scanning after viewing a consent explanation.
4. **Encryption at Rest**:
   - Vault files and thumbnails are encrypted with **AES-256-GCM** using a non-exportable 256-bit key in **Android Keystore**.
   - Each file uses a fresh random 96-bit IV.
5. **Encrypted Backups (`.docvault`)**:
   - User-chosen destination via Storage Access Framework.
   - Encrypted with **PBKDF2WithHmacSHA256** (210,000 iterations, random 16-byte salt) + **AES-256-GCM** (random 12-byte IV).
6. **Temporary File Hygiene**:
   - Decrypted files created for PDF rendering, `FileProvider` sharing, or printing are placed in `cacheDir/secure_tmp/` and overwritten/deleted immediately after use, on `onStop()`, and on `Application.onCreate()`.
7. **Screen Capture Protection**:
   - Optional `FLAG_SECURE` toggle in Settings blocks screenshots and hides previews in Android Recents.
