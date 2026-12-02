# DocVault Technical Architecture

## Stack
- **Language**: Kotlin 2.0
- **UI**: Jetpack Compose (Material 3, custom warm-minimalist Light/Dark theme)
- **Navigation**: Navigation Compose across 18 screens
- **Persistence**: Room (SQLite) + DataStore Preferences
- **Camera & Pickers**: CameraX, Android System Photo Picker, Android System Document Picker
- **On-Device OCR**: Bundled ML Kit Text Recognition (Latin) + Android `PdfRenderer`

## Database Schema (Room)
- `categories`: 10 pre-seeded system categories (`identity`, `financial`, `education`, `medical`, `bills_receipts`, `insurance`, `property`, `travel`, `personal`, `others`) plus user-created custom categories.
- `subcategories`: Foreign-keyed to `categories` with cascade delete.
- `documents`: Stores title, original filename, category/subcategory FKs, detected document type, MIME type, size, encrypted file/thumb paths, SHA-256 hash, 64-bit OCR `textSimHash`, extracted `ocrText`, detected document date, and favorite flag.

## Document Processing Pipeline
1. **Ingest**: Bytes read from Photo Picker, Document Picker, or CameraX capture.
2. **Exact Duplicate Check**: SHA-256 compared against `documents.sha256Hash`.
3. **On-Device OCR**: Images decoded and processed by ML Kit; PDFs rendered up to 3 pages via `PdfRenderer`.
4. **Near-Duplicate Check**: 64-bit SimHash computed over normalized OCR tokens; Hamming distance `<= 5` flags a candidate.
5. **Classification & Smart Naming**: `DocumentClassifier` assigns category, subcategory, and document type; `SmartNamer` extracts dates and builds a clean filename.
6. **Encryption & Storage**: `VaultCrypto` encrypts the payload and thumbnail using AES-256-GCM (Android Keystore) before writing to internal storage.
