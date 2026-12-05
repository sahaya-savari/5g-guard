# Security Policy

## Supported Versions

Only the latest release of **5G Guard** on `main` receives security fixes.

## Reporting a Vulnerability

If you discover a security issue (for example, in the self-update verification, `UpdateApkProvider`, SQLite storage, or intent handling):

1. **Do not** open a public GitHub issue with exploit details.
2. Report it privately through **GitHub Security Advisories** on `https://github.com/sahaya-savari/5g-guard/security` (or contact the maintainer via GitHub profile `@sahaya-savari`).
3. Include:
   - App version and Android version
   - Steps to reproduce
   - Expected vs. actual behavior

## Security Guarantees

- No ads, no analytics, and no cloud backend.
- All monitoring history stays on-device in private app storage (`android:allowBackup="false"`).
- Self-updates verify HTTPS host allowlists, exact asset URL, byte size, SHA-256 digest, and matching signing certificate against the installed package before invoking Android's package installer.
