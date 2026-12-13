# NIMACT Browser Security, Privacy Policy & Terms Templates

## Security Architecture
- **Certificate Validation:** Neither Android WebView nor Qt WebEngine ever disables SSL/TLS validation. Invalid certificates terminate loading and display an explicit security warning.
- **Credential Protection:**
  - Android: 256-bit AES-GCM keys generated and stored inside `AndroidKeyStore`; Master Passphrase hashed with `PBKDF2WithHmacSHA256` (120,000 iterations, 16-byte random salt).
  - Windows: 256-bit AES-GCM key wrapped with Windows DPAPI (`CryptProtectData`); Master Passphrase hashed with `PBKDF2-HMAC-SHA256`.
- **End-to-End Encrypted Sync:** Optional sync derives a client-side AES-256-GCM key from the user's E2E passphrase (`deriveE2eSyncKey`), ensuring the backend server only stores opaque ciphertext blobs.

## Privacy Policy Template (For Publishing)
NIMACT Browser ("we", "our") processes browsing history, bookmarks, downloads, and saved credentials locally on your device. We do not sell personal data or transmit browsing telemetry to NIMACT servers. If you voluntarily configure an optional NIMACT Sync server, your synced data is encrypted on your device prior to upload.

## Terms of Use Template
NIMACT Browser v1.0.0 is provided "as is" under the MIT License without warranty of any kind. Users are responsible for complying with applicable laws and website terms while browsing.
