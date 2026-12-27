# Privacy and backup

This document records only the privacy and storage properties the current code and manifest can substantiate. It does not choose a backup policy.

Related architecture notes: [ADR-0009](../architecture/decisions/ADR-0009-android-backup-and-user-data-privacy.md), [ADR-0004](../architecture/decisions/ADR-0004-local-persistence-and-offline-operation.md), [data and measurements](data-and-measurements.md), [reminders](reminders.md).

> **Owner decision required.** Android backup is currently enabled, and the backup XML files contain no effective include or exclude rules. Local-only app architecture does not mean Android OS backup is disabled. The project owner has not approved a backup or device-transfer policy in this repository.

## What the app does not implement

GesundMe has no application-managed account, backend, or remote sync client.

Evidence:

- [`AndroidManifest.xml`](../../app/src/main/AndroidManifest.xml) declares `POST_NOTIFICATIONS` and `RECEIVE_BOOT_COMPLETED`. It does not declare `INTERNET`.
- [`app/build.gradle.kts`](../../app/build.gradle.kts) has no HTTP, account, or sync client dependency.
- `app/src/main` contains no Retrofit, OkHttp, Firebase, or account APIs.

Absence of an app-owned network client does not keep data on the device. Android backup and device transfer are platform features and are controlled separately.

## Local stores and the sandbox boundary

The app stores user data in three local Android stores:

| Store | Name | Contents | Source |
|---|---|---|---|
| Room | `gesundme_database` | Weight entries | [`DatabaseModule.kt`](../../app/src/main/java/com/n0wa/gesundme/di/DatabaseModule.kt), [`GesundMeDatabase.kt`](../../app/src/main/java/com/n0wa/gesundme/data/local/db/GesundMeDatabase.kt) |
| Preferences DataStore | `user_settings` | Height, units, reminder settings, privacy flag | [`UserPreferencesDataStore.kt`](../../app/src/main/java/com/n0wa/gesundme/data/datastore/UserPreferencesDataStore.kt) |
| SharedPreferences | `weight_reminder_delivery` | Last notified local date | [`ReminderDeliveryAndroid.kt`](../../app/src/main/java/com/n0wa/gesundme/core/notification/ReminderDeliveryAndroid.kt) |

These files live in the app's private storage. The Android application sandbox is the local storage boundary for ordinary app-to-app access. Other apps cannot read those files through the normal sandbox rules.

That sandbox boundary is not encryption, and it is not a defence against a rooted device, ADB backup or extraction on a debuggable or compromised device, or a platform restore onto another device.

## Encryption at rest

The current implementation does not add app-level database or preference encryption.

- [`DatabaseModule`](../../app/src/main/java/com/n0wa/gesundme/di/DatabaseModule.kt) opens Room with `Room.databaseBuilder(...).build()`. It does not install SQLCipher or another `SupportFactory`.
- DataStore uses the default Preferences DataStore.
- Reminder state uses ordinary `SharedPreferences` with `MODE_PRIVATE`.
- `app/src/main` contains no AndroidX Security crypto, `EncryptedSharedPreferences`, or `MasterKey` usage.

Device-level file encryption, if the device provides it, is a platform property. This repository does not add a second encryption layer on top of Room, DataStore, or SharedPreferences.

## Optional app lock

`privacyEnabled` defaults to `false`. The Settings card labels the feature "Privacy Protection" and "Require authentication to access the app".

The lock is a UI access gate. It does not encrypt Room, DataStore, or the reminder SharedPreferences file, and it does not protect those files at rest.

### Enabling and disabling

[`SettingsScreen`](../../app/src/main/java/com/n0wa/gesundme/feature/settings/SettingsScreen.kt) handles the switch:

- Turning the lock on requires an available biometric or device credential, then a successful [`BiometricPrompt`](../../app/src/main/java/com/n0wa/gesundme/core/security/BiometricAuthHelper.kt). Success sets `privacyEnabled` and immediately saves settings.
- If no authentication method is available, the switch stays off and the screen shows `No authentication method available...`.
- Cancel or authentication error leaves the lock off.
- Turning the lock off does not require authentication. That change stays in UI state until Save.

### Unlock lifecycle

[`MainActivity`](../../app/src/main/java/com/n0wa/gesundme/app/MainActivity.kt) wraps the UI in `PrivacyProtectedContent`:

1. Wait until settings finish loading. Until then the screen shows a progress indicator and does not compose the app content.
2. If privacy is disabled, show the app.
3. If privacy is enabled and [`BiometricAuthHelper.isAuthenticationAvailable`](../../app/src/main/java/com/n0wa/gesundme/core/security/BiometricAuthHelper.kt) is true, show `BiometricPrompt` with title `Authentication Required`.
4. Success sets `isAuthenticated` and shows the app.
5. Cancel or error leaves `isAuthenticated` false. The content stays hidden behind the progress indicator.

`isAuthenticated` is Compose `remember` state. It is not saved across activity recreation. `MainActivity.onResume()` reconciles reminders. It does not reset the unlock flag. Leaving the app and returning without destroying the activity therefore does not by itself re-prompt.

If privacy is enabled and no biometric or device credential is available at launch, `MainActivity` currently allows access. Settings refuses to enable the lock in that state, but a later loss of credentials, or restored settings, can reach this launch path.

### Authenticators

[`BiometricAuthHelper`](../../app/src/main/java/com/n0wa/gesundme/core/security/BiometricAuthHelper.kt) prefers `BIOMETRIC_STRONG or DEVICE_CREDENTIAL`. If that combination is unavailable, it falls back to `DEVICE_CREDENTIAL` alone. The app manifest does not declare `USE_BIOMETRIC`. The AndroidX biometric library is the biometric dependency.

The prompt authenticates the user. It does not derive a database key.

## Notifications

Reminder notifications use generic strings from [`strings.xml`](../../app/src/main/res/values/strings.xml):

- Title: `Weight Reminder`
- Text: `Don't forget to enter your weight measurement today!`

[`NotificationHelper`](../../app/src/main/java/com/n0wa/gesundme/core/notification/NotificationHelper.kt) does not put a weight value, BMI, or entry timestamp in the notification. Tapping the notification opens `MainActivity`.

Notification permission and channel behaviour are documented in [reminders](reminders.md). A posted notification can still appear on a lock screen or in the shade according to system settings. The app does not set a custom notification visibility.

## Screenshots and recents

`app/src/main` does not set `FLAG_SECURE` and does not call `setRecentsScreenshotEnabled`. The app does not implement screenshot or recents protection.

While the lock is waiting for authentication, `MainActivity` shows a progress indicator instead of weight content. After unlock, the ordinary UI can appear in screenshots and in the recents thumbnail.

## Android backup configuration

Current manifest values in [`AndroidManifest.xml`](../../app/src/main/AndroidManifest.xml):

```xml
android:allowBackup="true"
android:fullBackupContent="@xml/backup_rules"
android:dataExtractionRules="@xml/data_extraction_rules"
```

[`BackupRulesAuditTest.kt`](../../app/src/test/java/com/n0wa/gesundme/data/BackupRulesAuditTest.kt) asserts that `allowBackup` remains true and that the XML files remain the sample templates.

### `backup_rules.xml`

[`backup_rules.xml`](../../app/src/main/res/xml/backup_rules.xml) is the Android Studio sample. The `<full-backup-content>` element contains only commented sample `<include>` and `<exclude>` lines. There is no active rule. The file comment says it is ignored on devices older than API 31. Android documentation says that on Android 12 and higher, `android:fullBackupContent` is ignored when `android:dataExtractionRules` is present. This app targets SDK 36 and has `minSdk` 28, so the older file still matters on Android 9 through 11 devices.

### `data_extraction_rules.xml`

[`data_extraction_rules.xml`](../../app/src/main/res/xml/data_extraction_rules.xml) is the Android Studio sample:

- `<cloud-backup>` contains only a TODO comment. It has no `<include>` or `<exclude>` rule.
- `<device-transfer>` is entirely commented out, so that section is absent.

No rule currently names `gesundme_database`, `user_settings`, or `weight_reminder_delivery`.

### Default platform behaviour under this configuration

Android Auto Backup documentation: [Back up user data with Auto Backup](https://developer.android.com/identity/data/autobackup). Android 12 backup changes: [Behavior changes: Apps targeting Android 12](https://developer.android.com/about/versions/12/behavior-changes-12).

With `allowBackup="true"` and no effective include or exclude rules:

- Cloud backup is enabled, subject to the user's device backup settings and Google account.
- Device-to-device transfer is enabled by the platform default.
- Official documentation states that if a backup mode has no rules, that mode is fully enabled for the default content set, excluding cache and no-backup directories.
- The default Auto Backup set includes SharedPreferences, internal files, and databases. Room databases, Preferences DataStore files, and the reminder SharedPreferences file fall in those default locations.

This repository has no restore test. The statements above describe the checked-in configuration and the platform defaults. They are not a measured restore of GesundMe data.

The app has no custom `BackupAgent`. Restore, if it happens, is platform restore of app files.

In-app JSON export, JSON restore, and CSV import are a separate user action in Settings. They use the Android document picker and `ContentResolver`. They do not change `allowBackup`, `backup_rules.xml`, or `data_extraction_rules.xml`. A JSON file written to a user-chosen destination is not automatically included in Android Auto Backup, and the app does not upload that file to Google Drive.

JSON backups are readable UTF-8 and are not encrypted by the app. See [backup and CSV import](../backup/user-guide.md) and [backup, restore, and CSV import](backup-restore-and-csv-import.md).

## Owner decision required

The current repository leaves backup enabled with sample XML. The owner needs to choose a policy. This document does not select one.

| Option | What it would mean | Trade-off to evaluate |
|---|---|---|
| A. Keep Android cloud backup and device transfer enabled | Leave `allowBackup="true"` and either keep defaults or write explicit include rules | Weight history and settings can move with the user's Google backup or a new-device transfer. Restore after device replacement is easier. Health data can leave the original device through the platform. |
| B. Allow device-to-device transfer but opt out of cloud backup where supported | Use Android 12+ `<cloud-backup>` and `<device-transfer>` rules separately, and keep older `fullBackupContent` rules for Android 11 and lower | A cable or local transfer can still move data to a new device. Cloud copies in the user's Google backup would be reduced or removed where the platform honours the cloud opt-out. |
| C. Disable backup | Opt out of cloud backup and device transfer after checking Android 12+ behaviour | Local data is less likely to leave through platform backup. Device replacement would not restore history through Auto Backup. On apps targeting Android 12+, `android:allowBackup="false"` disables cloud backup, but official documentation states that on some manufacturers it does not disable device-to-device transfer. A full opt-out on those devices needs `dataExtractionRules` that exclude the relevant domains for both `<cloud-backup>` and `<device-transfer>`, plus the older rules for Android 11 and lower. |

Portability and privacy pull in opposite directions. Keeping backup helps a user recover history after a phone replacement. Disabling or narrowing backup reduces platform copies of weight history and settings. The privacy lock does not decide this. It only gates the UI on a device that already has the files.

After a decision, the owner would need to update the manifest or XML, update [`BackupRulesAuditTest`](../../app/src/test/java/com/n0wa/gesundme/data/BackupRulesAuditTest.kt), and record the chosen policy in [ADR-0009](../architecture/decisions/ADR-0009-android-backup-and-user-data-privacy.md). Until then, treat the sample files as unfinished configuration.

## What is not covered

The current implementation does not claim protection against:

- Root access or other compromise of the device
- ADB extraction, including `adb backup` where the platform still allows it
- Copying app-private files from a compromised or unlocked debug environment
- Screenshots and recents thumbnails after the UI is visible
- Android cloud backup and device-to-device transfer under the current manifest and XML
- Reading an exported JSON backup, which is unencrypted readable text
- Reading Room, DataStore, or SharedPreferences files if those files are obtained outside the UI lock

The app lock hides Compose content until authentication succeeds, except for the launch path where privacy is enabled and no authenticator is available. It does not make the stored files unreadable.

## Implementation references

- [`AndroidManifest.xml`](../../app/src/main/AndroidManifest.xml)
- [`backup_rules.xml`](../../app/src/main/res/xml/backup_rules.xml)
- [`data_extraction_rules.xml`](../../app/src/main/res/xml/data_extraction_rules.xml)
- [`MainActivity.kt`](../../app/src/main/java/com/n0wa/gesundme/app/MainActivity.kt)
- [`BiometricAuthHelper.kt`](../../app/src/main/java/com/n0wa/gesundme/core/security/BiometricAuthHelper.kt)
- [`SettingsScreen.kt`](../../app/src/main/java/com/n0wa/gesundme/feature/settings/SettingsScreen.kt)
- [`DatabaseModule.kt`](../../app/src/main/java/com/n0wa/gesundme/di/DatabaseModule.kt)
- [`UserPreferencesDataStore.kt`](../../app/src/main/java/com/n0wa/gesundme/data/datastore/UserPreferencesDataStore.kt)
- [`ReminderDeliveryAndroid.kt`](../../app/src/main/java/com/n0wa/gesundme/core/notification/ReminderDeliveryAndroid.kt)
- [`NotificationHelper.kt`](../../app/src/main/java/com/n0wa/gesundme/core/notification/NotificationHelper.kt)

## Tests

- [`BackupRulesAuditTest.kt`](../../app/src/test/java/com/n0wa/gesundme/data/BackupRulesAuditTest.kt)
- [`UserPreferencesMapperTest.kt`](../../app/src/test/java/com/n0wa/gesundme/data/datastore/UserPreferencesMapperTest.kt)
- [`SettingsViewModelTest.kt`](../../app/src/test/java/com/n0wa/gesundme/feature/settings/SettingsViewModelTest.kt)
