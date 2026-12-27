# ADR-0009: Android backup and user-data privacy

## Status

Owner decision required.

## Date / documentation baseline

Documented against `main` at `a0f8f982752dec7e27f0dee9bb2416537e71ad05` on 22 December 2026. The repository does not contain an explicit product decision that weight history and settings must stay only on the device, or that they must be included in cloud backup and device transfer.

## Context

GesundMe stores weight history in Room and settings in DataStore. An optional privacy lock can require biometric or device-credential authentication before the UI is shown. Android backup is controlled by the manifest and by backup XML files. Those files currently do not define an include or exclude policy.

## Decision / current implementation

This ADR records the observed configuration. It does not choose a backup policy.

Observed state:

- `AndroidManifest.xml` sets `android:allowBackup="true"`.
- The application points at `@xml/backup_rules` and `@xml/data_extraction_rules`.
- `backup_rules.xml` is the Android Studio sample. Its `<full-backup-content>` element contains only commented sample rules. The file comment says it is ignored on devices older than API 31.
- `data_extraction_rules.xml` is the Android Studio sample. `<cloud-backup>` contains only a TODO comment. `<device-transfer>` is entirely commented out.
- No include or exclude rule currently names the Room database, the `user_settings` DataStore, or the `weight_reminder_delivery` SharedPreferences file.

Privacy lock, which is implemented:

- `UserSettings.privacyEnabled` defaults to false.
- When it is enabled, `MainActivity` waits until settings finish loading, then asks `BiometricAuthHelper` to authenticate with `BIOMETRIC_STRONG` or `DEVICE_CREDENTIAL`.
- The lock gates app access. It does not encrypt Room, DataStore, or the reminder SharedPreferences file. No SQLCipher or AndroidX Security crypto usage was found in `app/src/main`.

Implication of the observed backup state, not a tested restore:

- With backup enabled and no exclusion rules, Android Auto Backup and device-to-device transfer use the platform default data set.
- The current repository does not guarantee that weight history or settings remain only on the physical device.
- Settings also has in-app JSON export/restore and CSV import through the document picker. That file flow is separate from Android Auto Backup and does not change the manifest or backup XML files. JSON backups are readable and are not encrypted by the app.

## Alternatives considered

These are product choices the owner still needs to make. This ADR does not select one.

- Leave backup enabled and keep the sample XML files, which is the current repository state.
- Keep backup enabled and add explicit include or exclude rules for Room, DataStore, and reminder preferences.
- Set `android:allowBackup="false"` so the app opts out of Android backup.
- Treat device transfer separately from cloud backup, which Android 12+ data-extraction rules can express, but the current XML does not.

## Trade-offs and consequences

- The privacy lock is acceptable for the MVP as an app-access gate only. It is not evidence that stored data is encrypted.
- The current configuration does not document an intentional backup policy. A reader cannot tell from the XML whether health data was meant to be backed up.
- Disabling backup would reduce the chance of restoring health data onto another device, and would also remove the platform restore path after a device replacement.
- Enabling backup with explicit rules would make the policy reviewable. The current sample files do not do that.
- The privacy lock can hide the UI on a shared device. It does not protect data if the database files are copied from the device or restored by the platform.

## Failure modes / limitations

- A user who expects local-only storage is not given that guarantee by the current manifest and XML.
- A restore from backup could replace or merge local app data according to platform behavior. The app has no custom backup agent.
- If privacy is enabled and no biometric or device credential is available, the settings flow refuses to enable the lock. The exact user-facing error is in `SettingsScreen`.
- `BackupRulesAuditTest` currently asserts that the sample XML files remain unmodified. Changing backup policy would require updating that test as well as the XML.

## Revisit conditions

The owner needs to confirm the backup and device-transfer policy before this ADR can move out of `Owner decision required`. After that decision, update the manifest or XML, update `BackupRulesAuditTest`, and record the chosen policy here. Do not treat the current sample files as a completed privacy design.

## Implementation references

- [`app/src/main/AndroidManifest.xml`](../../../app/src/main/AndroidManifest.xml)
- [`app/src/main/res/xml/backup_rules.xml`](../../../app/src/main/res/xml/backup_rules.xml)
- [`app/src/main/res/xml/data_extraction_rules.xml`](../../../app/src/main/res/xml/data_extraction_rules.xml)
- [`app/src/main/java/com/n0wa/gesundme/app/MainActivity.kt`](../../../app/src/main/java/com/n0wa/gesundme/app/MainActivity.kt)
- [`app/src/main/java/com/n0wa/gesundme/core/security/BiometricAuthHelper.kt`](../../../app/src/main/java/com/n0wa/gesundme/core/security/BiometricAuthHelper.kt)
- [`app/src/main/java/com/n0wa/gesundme/data/local/db/GesundMeDatabase.kt`](../../../app/src/main/java/com/n0wa/gesundme/data/local/db/GesundMeDatabase.kt)
- [`app/src/main/java/com/n0wa/gesundme/data/datastore/UserPreferencesDataStore.kt`](../../../app/src/main/java/com/n0wa/gesundme/data/datastore/UserPreferencesDataStore.kt)
- [`app/src/main/java/com/n0wa/gesundme/core/notification/ReminderDeliveryAndroid.kt`](../../../app/src/main/java/com/n0wa/gesundme/core/notification/ReminderDeliveryAndroid.kt)

## Test references

- [`app/src/test/java/com/n0wa/gesundme/data/BackupRulesAuditTest.kt`](../../../app/src/test/java/com/n0wa/gesundme/data/BackupRulesAuditTest.kt)
- [`app/src/test/java/com/n0wa/gesundme/feature/settings/SettingsViewModelTest.kt`](../../../app/src/test/java/com/n0wa/gesundme/feature/settings/SettingsViewModelTest.kt)
- [`app/src/test/java/com/n0wa/gesundme/data/datastore/UserPreferencesMapperTest.kt`](../../../app/src/test/java/com/n0wa/gesundme/data/datastore/UserPreferencesMapperTest.kt)
