# JPN

JPN is an Android VPN client built around Xray-core, with support for VLESS connections and a separate TURN mode using WireGuard-based subscription entries.

## Features

- Import subscriptions by URL, pasted text, or QR code.
- Connect through VLESS using Android's `VpnService` and Xray-core.
- Use TURN mode with supported WireGuard subscription entries.
- Configure site-based routing and DNS behavior.
- Configure per-app routing for TUN and TURN modes independently.
- Update subscriptions and GeoIP/GeoSite databases automatically.
- Handle TURN CAPTCHA challenges through an in-app browser.

## Download

Download the latest published APK from the [GitHub Releases](https://github.com/Jimi66/JPN/releases) page.

Install the APK on an Android device. For future updates, install a release signed with the same JPN release key over the existing app; this preserves the app's local data and settings.

## Build

The Android APK is built by GitHub Actions using the workflow in `.github/workflows/android.yml`.

The workflow:
1. Checks out the pinned TURN core and applies the JPN socket-protection patches.
2. Builds the Android ARM64 TURN executable.
3. Builds the pinned Xray/libXray Android library.
4. Builds the JPN release APK and signs it when the release keystore secrets are configured.
5. Uploads the APK as a workflow artifact.

The workflow runs on pushes to the `jpn-1.3.5` branch and can also be started manually with `workflow_dispatch`.

### Required release secrets

To produce a signed release build, configure these GitHub Actions repository secrets:

- `JPN_KEYSTORE_BASE64`
- `JPN_KEYSTORE_PASSWORD`
- `JPN_KEY_ALIAS`
- `JPN_KEY_PASSWORD`

Never commit the keystore or signing passwords to the repository.

## Technical baseline

- Kotlin
- Android Gradle Plugin 8.7.3
- Gradle 8.9
- JDK 17
- Android compile SDK 35
- Minimum Android SDK 26 (Android 8.0)
- Xray/libXray source pinned to commit `5a0f7d8d1c28b34afb5727b04b26a10f6dbac7e3`
- TURN core pinned to commit `e8a96967dc66f3dbd631596ea6a8b9fe03f9be69`

## Third-party components and licenses

JPN includes third-party components, including Xray/libXray and the VK TURN proxy core. See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) for component references and license information.


## Stable baseline

See [STABLE_BASELINE.md](STABLE_BASELINE.md) for the verified JPN 1.3.5 + TURN server v1.1.1 configuration and the rollback boundary for the experimental Session ID work.
