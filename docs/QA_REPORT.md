# QBill v1.0.0 (1) — Release & QA Verification Report

- **Package ID:** `com.pmdeveloper.qbill` | **Version:** `1.0.0 (1)` | **targetSdk:** `36` | **minSdk:** `26` | **ABI:** `arm64-v8a`
- **Monetization:** Hybrid Freemium — `qbill_pro_lifetime` (`pro-lifetime`, fallback **฿49** / `$1.49`) + AdMob Rewarded (`ca-app-pub-9345246520898076~4837226725` / `ca-app-pub-9345246520898076/8134628850`) + Google UMP Consent.

## Verified Evidence
1. **Host Unit Tests (`HostBillLogicTest.java`):** **21 / 21 PASS** (EMVCo PromptPay dynamic mobile & static Tax ID payloads, exact CRC-16/CCITT-FALSE `22E0`, Thai + English itemized receipt parsing, SC 10% & VAT 7% proportional split calculation, LINE summary formatting).
2. **Release Build & Signing (`gradle.bat assembleRelease bundleRelease`):**
   - `BUILD SUCCESSFUL in 1m 8s` (AGP `8.7.2`, R8 `minifyEnabled true` + `shrinkResources true`, NDK `SYMBOL_TABLE`).
   - `release_out/qbill-release.aab`: `13.01 MB` | `jarsigner -verify`: `jar verified.`
   - `release_out/qbill-release.apk`: `11.65 MB` | `zipalign -c -P 16 4`: **exit 0** (16 KB aligned) | `apksigner verify`: **exit 0**.
3. **Device Smoke Check (`SM_G770F` / `adb-RF8N30L7JBE-qFTOoF._adb-tls-connect._tcp`):**
   - `adb install -r release_out/qbill-release.apk`: **Success**
   - Launch via `monkey`: running PID `3653`, `0` FATAL crashes in `logcat`.
   - Note: Device screen was locked (`mWakefulness=Dreaming`), so live unlocked screenshot inspection awaits device unlock.
