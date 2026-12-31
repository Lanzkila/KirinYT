# KirinYT backup formats

KirinYT supports three backup file formats. All formats carry the same backup schema and can be restored from the Backup & Restore settings page.

- `.json`: UTF-8 JSON, compatible with existing KirinYT JSON backups.
- `.txt`: a readable UTF-8 header followed by the restorable JSON payload.
- `.kyt`: the KirinYT-specific versioned container. Version 1 starts with the six-byte `KYT1\\r\\n` signature, followed by a GZIP-compressed UTF-8 JSON payload.

The importer detects the content signature rather than trusting the filename extension. Existing `.json` backups remain supported.

KYT compression is not encryption. Backups can include browser cookies and other private data, so keep backup files in a private location and do not publish them.
