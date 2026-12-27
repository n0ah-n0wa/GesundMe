# Backup and CSV import

This guide describes the in-app file actions on Settings. It is not Android Auto Backup, and it is not cloud sync.

Related format notes: [backup JSON format](README.md). Platform backup policy: [privacy and backup](../engineering/privacy-and-backup.md).

## Where to find the actions

Open **Settings**. The **Data & Backup** card has three actions:

- **Export backup**
- **Restore from backup**
- **Import measurements from CSV**

The card warns that JSON backups contain personal weight history and are not encrypted by the app. Save them in a location you trust.

## JSON export

**Export backup** opens the Android document picker. The suggested file name is `gesundme-backup-YYYY-MM-DD.json`.

The file is UTF-8 JSON. It includes:

- every weight entry, as `timestampEpochMillis` and canonical `weightKg`
- portable settings, when present: measurement system, height in centimetres, and reminder enabled/hour/minute
- app metadata: application id, version name, and version code

The file does not include:

- Room row ids
- the privacy lock
- reminder delivery state, including the last notified date
- notification permission or channel state
- biometric or device-credential state

The app writes the file you choose. It does not upload the backup, and it does not put the file in Google Drive by itself. If the picker destination is a cloud folder, that is the document provider you selected, not an app sync feature.

JSON backups are readable text. Anyone who can open the file can read the weights, timestamps, height, and reminder settings.

## JSON restore

**Restore from backup** opens a JSON file and shows a preview. Opening the preview does not change local history or settings.

The preview shows format version, creation time, entry count, date range, whether settings are included, warnings, and duplicates.

**Restore settings** starts off. You can turn it on only when the file includes settings. Restoring settings never copies the privacy lock from the backup. The current device keeps its own lock.

Merge is the default:

- Existing measurements stay.
- Exact duplicates are skipped.

Replace removes current weight history and writes the backup measurements. Replace asks for a separate confirmation: **Replace weight history?** An empty backup with Replace makes history empty.

The file is read and validated again before any write. A file larger than 10 MiB is rejected.

If weight history is imported and settings restore then fails, the screen reports that history was imported and settings were not restored. Use **Retry settings restore**. That retry restores settings only. It does not import the weights again.

## CSV measurement import

**Import measurements from CSV** reads a spreadsheet export. CSV import never restores settings.

The app accepts CSV, comma-separated, plain text, and Excel MIME types through the document picker. It reads the file as UTF-8, including an optional BOM. The file limit is 10 MiB.

### Preparing a CSV from Excel

1. Keep a header row.
2. Include a date column and a weight column. Optional columns: unit and time.
3. Save or export as CSV. UTF-8 is required.
4. If Excel uses `;` as the list separator, leave that file as-is. GesundMe can detect comma, semicolon, or tab. If more than one delimiter looks valid, the app asks you to choose.

Example:

```csv
date,weight,unit
2024-01-15,84.6,kg
2024-01-16,186.5,lb
```

A `weight_kg` header hints kilograms. `weight_lb` or `weight_lbs` hints pounds. A generic `weight` header does not assume a unit. If there is no unit column, you must still choose kg or lb.

Recognized units: `kg`, `kgs`, `kilogram`, `lb`, `lbs`, `pound`, `pounds`.

Dates may be `yyyy-MM-dd`, `dd.MM.yyyy`, or a slash date. `03/04/2024` is ambiguous, so the app waits for US `MM/dd/yyyy` or day-first `dd/MM/yyyy`. A date with no time is stored at 12:00 local time. Decimal dots and commas are accepted. Mixed separators wait for your choice.

CSV rejects dates before 1970 and dates after today. A date-only row for today is allowed. A date-and-time value in the future is rejected.

### Mapping, preview, Merge, and Replace

The app suggests columns and waits when a choice is ambiguous. Preview counts valid rows, invalid rows, and in-file duplicates. If some rows are invalid, import stays blocked until you choose **Import valid rows only**. A file with no valid rows cannot be imported.

Merge keeps existing history and skips duplicates. Replace deletes current history after confirmation, then inserts the unique valid CSV rows. CSV import does not change settings.

## What these actions do not do

- They do not encrypt the JSON or CSV file.
- They do not change Android Auto Backup or device-transfer rules.
- They do not add an account, backend, or app-owned cloud sync.
- They do not export CSV.
