# QBill — Product & Technical Specification (`docs/SPEC.md`)

- **App ID / Package:** `qbill` / `com.pmdeveloper.qbill`
- **Category:** Finance / Lifestyle Utility (`android`)
- **Min/Target SDK:** `26` / `36` (`compileSdk 34`, `arm64-v8a`, 16 KB page-aligned)
- **Monetization:** Hybrid Freemium — 3 free AI bill scans/day + AdMob Rewarded Video (`+2 scans`, `pub-9345246520898076` + UMP) + One-Time Lifetime Pro (`qbill_pro_lifetime`, `pro-lifetime`, fallback **฿49** / `$1.49` US).

## Core Architecture
1. **Offline Bill OCR (`QBillModelManager.java` + `BillOcrEngine.java`):** Bundles `openthai22_text.qocr` (8.2 MB) + `libqtensor_ocr_jni.so` (`com.qtensor.ocr.QTensorOcrNative`, KAIZEN-004).
2. **Thai/EN Itemized Parser & Proportional Split Engine (`BillCore.java`):** Extracts item name, qty (`2x`/`x2`), line total, SC 10%, VAT 7%, and allocates proportional shares per diner.
3. **Standard EMVCo Thai PromptPay QR (`PromptPayQr.java`):** Formats Tag `29` (`A000000677010111`) for 10-digit Thai mobile (`0066...`) or 13-digit Tax/National ID + THB (`5303764`) + dynamic amount (`54`) + exact CRC-16/CCITT-FALSE (`6304`), rendered with ZXing `3.5.3` + exported as crisp 2.5D Frosted LINE Split Card PNG (`QrAndCardExporter.java`).
