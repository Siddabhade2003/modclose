# Audit CSV flow

Put audit CSV files in `log-data/inbox/`. The parser polls every 60 seconds and accepts quoted CSV values (including commas and line breaks). It detects these supported layouts from their header names:

| Type | Value columns |
|---|---|
| Address | `old_address_corresponding`, `new_address_corresponding` |
| Email | `old_email`, `new_email` |
| Mobile | `old_mobile`, `new_mobile` |
| Income | `old_income`, `new_income` |
| Occupation | `old_occupation`, `new_occupation` |
| DDPI request | `ddpiActivationTime` |

All files require `client_id`, `DpCode`, and `created_at`. `Pan`, `section`, and `completed_at` are optional for DDPI files. Generic audit values are stored in `change_type`, `field_name`, `old_value`, and `new_value`.

`DpCode` may be an 8-digit or 16-digit identifier, stored without padding. Success writes one row per CSV record to `dpd1_audit_log`, marks the matching `dpd1_log_file` row `COMPLETED`, and moves the source file to `log-data/processed/` with `-processed` before the extension. Invalid or incomplete files remain in `log-data/inbox/`; the same `dpd1_log_file` row is marked `RETRY` and attempts again every poll.

The original filename remains the stable Fyers log-file identity. A conflicting existing archive with different content is never overwritten; the input remains in the shared inbox for operator review. See `SHARED-LOG-FLOW.md`.

Useful checks:

```sql
SELECT file_name,status,attempts,retry_count,rows_imported,last_error,created_at,updated_at
FROM dpd1_log_file
ORDER BY updated_at DESC;

SELECT boid AS dpcode,client_id,pan,section,change_type,field_name,old_value,new_value,
       log_created_at,log_completed_at,file_name
FROM dpd1_audit_log
WHERE boid='1208940005182243'
ORDER BY log_completed_at DESC;
```
