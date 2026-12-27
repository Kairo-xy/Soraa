# Security Policy

## Reporting a Vulnerability

Please report security issues privately through GitHub Security Advisories rather than opening a public issue.

## Security Design

- Archives (CBZ, ZIP, EPUB) are validated against Zip-Slip path traversal before reading entries.
- Provider API keys and tokens are excluded from JSON backups.
- No broad storage permissions (`READ_EXTERNAL_STORAGE`, `READ_MEDIA_*`) are requested.
- Release keystores are injected strictly via GitHub Actions secrets and deleted after each runner job.
