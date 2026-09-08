# Google Sign-In Setup for SubTrack BH

This checklist configures Google sign-in for both Android applications:

- Admin app: `com.leo.subtrackbh`
- Subscriber app: `com.leo.subtrackbh.subscriber`

The two package names are separate Android OAuth clients. Each client must contain every SHA certificate fingerprint used to sign that application.

## Current error and identified mismatch

Google error code 10 (`DEVELOPER_ERROR`) means the installed package name, signing certificate, or OAuth client configuration does not match the Firebase/Google Cloud registration.

The current debug certificate is:

- SHA-1: `11:02:73:C0:E9:D5:96:D2:3D:7E:6F:67:86:47:10:64:19:C1:84:47`
- SHA-256: `E3:35:95:82:E6:AD:57:5E:D5:1D:9A:51:3E:D5:93:AA:7D:3B:97:CA:A5:BD:27:90:16:BE:25:53:DB:E4:45:92`

These fingerprints are configured for the subscriber client but not the admin client. That mismatch matches the administrator error-code-10 message shown in Settings.

## 1. Register both Android applications

1. Open the Firebase console and select the SubTrack BH project.
2. Open **Project settings > General > Your apps**.
3. Confirm an Android app exists for `com.leo.subtrackbh`.
4. Confirm another Android app exists for `com.leo.subtrackbh.subscriber`.
5. Do not reuse one package registration for both modules.

## 2. Add signing certificate fingerprints

Add both SHA-1 and SHA-256 for every certificate that can sign an installed build.

### Debug

Run Gradle with Android Studio's bundled JDK:

```powershell
$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
.\gradlew.bat signingReport
```

Add the debug SHA-1 and SHA-256 shown above to **both** Firebase Android app registrations when both modules use the same debug keystore.

### Local release keystore

Use the `signingReport` output for the release variant, or inspect the certificate directly:

```powershell
keytool -list -v -keystore C:\path\to\release.keystore -alias your_alias
```

Add its SHA-1 and SHA-256 to the matching Firebase Android app registration. Never paste the keystore password into source files, documentation, chat logs, or Gradle files committed to version control.

### Google Play App Signing

For builds installed from Google Play, open **Play Console > Setup > App integrity > App signing**. Copy the **App signing key certificate** SHA-1 and SHA-256—not only the upload-key fingerprints—into the matching Firebase Android registration.

## 3. Enable Google Authentication

1. Open **Firebase Authentication > Sign-in method**.
2. Enable the **Google** provider.
3. Select a project support email and save.
4. In Google Cloud Console, check the OAuth consent screen.
5. If the consent screen is in Testing, add the administrator and intended subscriber accounts as test users.
6. Confirm the admin sign-in account is `leokmabuku@gmail.com`, which is the account currently allowed by the admin application.

## 4. Refresh module configuration

After changing package names or fingerprints, download a fresh `google-services.json` for each Firebase Android app:

- Admin file: `app/google-services.json`
- Subscriber file: `subscriber-app/google-services.json`

Do not copy the admin file into the subscriber module or the subscriber file into the admin module.

Build once, then verify the generated `default_web_client_id` resolves to the Firebase project's Web OAuth client. The application uses that value as the server client ID for Credential Manager. If the value is missing or belongs to another project, re-download the correct module file and confirm the Google Services Gradle plugin is applied.

## 5. Reinstall and verify

OAuth metadata can remain cached on the device. After refreshing configuration:

1. Uninstall the existing admin and subscriber apps from the test device.
2. Clean/rebuild with Android Studio's bundled JDK.
3. Install the admin debug build and sign in with `leokmabuku@gmail.com`.
4. Verify cloud sync uploads and downloads successfully.
5. Install the subscriber build and verify subscriber-email matching.
6. Repeat with a locally signed release build.
7. Repeat with a build installed from the Play internal-test track so the Play App Signing certificate is tested.
8. Verify offline fallback, sign-out/sign-in, and cloud resynchronization after reconnecting.

## JDK requirement on this machine

Use Android Studio's bundled JDK at `C:\Program Files\Android\Android Studio\jbr` for Gradle. The installed JDK 26 currently breaks Android's JDK image transform and is not a valid build baseline for this project.

## Security

Never commit or share Firebase Admin/service-account credentials, OAuth client secrets, module `google-services.json` files, release signing keys or passwords, or subscriber backup/export files. Store production credentials and backups outside the repository with access restricted to the administrator.
