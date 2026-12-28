# Security Hardening & Rotation Guide (SDPRG 05.x)

## Active Controls
- **HTTPS / Cleartext:** Enforced via `android/app/src/main/res/xml/network_security_config.xml` (cleartext allowed only for `10.0.2.2`, `localhost`, `127.0.0.1`). Production backend emits HSTS (`max-age=31536000; includeSubDomains`).
- **Certificate Pinning (05.32):** Template `<pin-set>` is prepared in `network_security_config.xml`. Owner action required:
  1. Generate primary SPKI SHA-256 hash: `openssl s_client -connect openword.umarazam.com:443 | openssl x509 -pubkey -noout | openssl pkey -pubin -outform der | openssl dgst -sha256 -binary | openssl enc -base64`.
  2. Obtain backup pin (next certificate/CA SPKI hash).
  3. Uncomment `<pin-set>` with an explicit future expiration date and test in staging before release.
- **Root / Emulator Detection (05.33):** `DeviceSecurityCheck.kt` provides non-blocking advisory detection. Critical authorization always remains enforced server-side.
- **Code Obfuscation & Symbols (05.34):** Release builds enable R8 (`isMinifyEnabled = true`, `isShrinkResources = true`). CI archives `mapping.txt` per release tag.
- **Screenshot Protection (05.35):** `SecureScreenEffect` applies `FLAG_SECURE` during Password Reset, Change Password, Data Export, and Permanent Account Deletion dialogs.
- **File Malware Scanning (05.23):** Avatar uploads currently validate magic bytes (JPEG/PNG/WebP), declared MIME type, and 2 MB cap. Hook point for async malware scanning (e.g., ClamAV or S3 GuardDuty Malware Protection) is noted as an owner infrastructure action.
- **Malware/Backup Rules:** `android:allowBackup="false"`, `data_extraction_rules.xml`, and `backup_rules.xml` prevent tokens and lesson caches from leaving the device via backup.
