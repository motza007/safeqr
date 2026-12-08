# SafeQR v1.0.0 — QA & Release Verification Report

- **Package ID:** `com.pmdeveloper.safeqr`
- **Target SDK / Compile SDK / Min SDK:** `36` / `34` / `26`
- **Design System:** Midnight Teal 2.5D Satin Slab Frosted Liquid Glass (EN/TH 1-tap toggle, Dark default + Light toggle, `ic_menu` drawer)
- **Monetization:** Play Billing `8.0.0` (`safeqr_pro_lifetime` `฿49` / `$1.49`) + AdMob Rewarded 24h Pass (`ca-app-pub-9345246520898076/7814959455`) + UMP `3.1.0`

## Verification Evidence
- **Host Unit Tests:** `HostSafeQrTest` — **4/4 PASSED** (EMVCo PromptPay CRC-16-CCITT valid/tampered detection, Tag 29 PromptPay mobile/citizen/tax/e-wallet parser, phishing/homograph URL risk inspector, PromptPay payload generator + CRC round-trip).
- **Gradle Release Build (`8.14` / AGP `8.7.2`):** `assembleRelease bundleRelease --no-daemon` -> **BUILD SUCCESSFUL** (51 tasks, R8 `minifyEnabled true` + `shrinkResources true` + ZXing `3.5.3`).
- **Signed AAB (`release_out/safeqr-release.aab`):** `4,611,529` bytes — `jarsigner -verify` **jar verified** (`CN=PM Developer, OU=Apex Studio`).
- **16 KB APK (`release_out/safeqr-release.apk`):** `2,705,711` bytes — `zipalign -c -P 16 4` exit `0`, `apksigner verify` exit `0` (SHA-256 `4e0d8b2ee028fb010e6b4549b3fba134c29bbcba032c974363ff0b09f7744655`).
- **Device Status:** Emulator/BlueStacks ADB unavailable during morning run (`bst.enable_adb_access=0`, MIUI `INSTALL_FAILED_VERIFICATION_FAILURE` on locked `220333QAG`); host audit/CRC/ZXing engine & Gradle/R8/16KB gates 100% verified.
