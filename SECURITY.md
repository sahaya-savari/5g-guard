# Security Policy

## Supported Versions

Security fixes are applied to `main` and carried into the next official release.

## Reporting a Vulnerability

If you discover a security issue (for example, in the self-update verification, `UpdateApkProvider`, SQLite storage, or intent handling):

1. **Do not** open a public GitHub issue with exploit details.
2. Use [private vulnerability reporting](https://github.com/sahaya-savari/5g-guard/security/advisories/new) if available. Otherwise request a private channel from the [maintainer](https://github.com/sahaya-savari) before sharing reproduction details.
3. Include:
   - App version and Android version
   - Steps to reproduce
   - Expected vs. actual behavior
   - Redacted evidence only. Remove subscriber identifiers, phone numbers, IP addresses, local paths, and device logs unrelated to the report.

## Security Guarantees

- No ads, no analytics, and no cloud backend.
- All monitoring history stays on-device in private app storage (`android:allowBackup="false"`).
- Self-updates verify HTTPS host allowlists, exact asset URL, byte size, SHA-256 digest, and matching signing certificate against the installed package before invoking Android's package installer.
