# BackupYar (پشتیبان‌یار)

BackupYar is an Android app for local backup, restore and direct phone-to-phone transfer of contacts, call history, SMS messages and files. Developed by **Mr.PC**.

## Download

- **Latest signed APK:** [GitHub Releases](../../releases/latest) (`BackupYar-free-release.apk`, checksum in `SHA256SUMS.txt`)
- Package name: `ir.mrpc.backupyar`
- Minimum Android version: Android 10 (API 29)
- Languages: Persian and English
- Distribution: Cafe Bazaar and GitHub Releases

## Contact

- Email: ali_faraji78@yahoo.com
- Phone: +989101945752

## Why the app asks for SMS permissions (for reviewers)

| Permission / role | Why it is needed |
|---|---|
| `READ_SMS` | Read messages only to back them up or transfer them when the user chooses to |
| `RECEIVE_SMS` | While BackupYar is temporarily the default SMS app during a restore, save incoming messages to the phone inbox so they are not lost |
| Default SMS app role | Android only lets the default SMS app write messages, so it is needed to restore SMS |

- The app explains a permission before requesting it.
- SMS data is not uploaded to any server. It leaves the phone only when the user shares a backup file or sends it to another phone. Direct transfers are encrypted with AES-256-GCM.
- `INTERNET` is used for the first-launch connection check and Cafe Bazaar purchase verification, and for local-network sockets during phone-to-phone transfer.
- SMS features require a paid plan in the public build.

Privacy Policy: [English](store/privacy-policy-en.md) · [فارسی](store/privacy-policy-fa.md)

## Plans

- **Free:** pick and send files, up to 5 files per transfer.
- **Premium (one-time purchase through Cafe Bazaar):** unlimited sending, contacts, call history and SMS backup, restore and transfer, deep search, duplicate detection, factory reset tools, backup password and app lock.

## Build variants

- `free`: the public store build.
- `premium`: a test build with paid features unlocked. Not for distribution.

```bash
gradle :app:assembleFreeRelease   # needs the signing key and the Cafe Bazaar RSA key
gradle :app:assemblePremiumDebug  # test build
```

## Release build

Run `.github/workflows/release.yml` from the Actions tab. It builds the signed `freeRelease` APK and publishes it with its SHA-256 checksum to GitHub Releases. Required repository secrets: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`, `BAZAAR_RSA_KEY`. Never commit the keystore or passwords.
