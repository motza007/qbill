# Privacy Policy — QBill: AI Bill Split & QR

**Last Updated:** December 7, 2026  
**Developer:** PM.Developer  
**Package ID:** `com.pmdeveloper.qbill`  
**Website:** `https://motza007.github.io`  
**Contact:** `pm.androids@gmail.com`

## 1. 100% On-Device Receipt Scanning & Bill Splitting
QBill extracts menu items and prices from restaurant receipts locally on your Android device using QTensor Offline AI OCR (`openthai22_text.qocr`).
- Receipt photos, diner names, bill totals, and PromptPay IDs are stored strictly on your device and are **never uploaded** to PM.Developer servers or external cloud AI APIs.

## 2. Permissions & Storage Access
- **SAF Photo Picker & Camera Capture:** Used only when you choose or snap a receipt photo to split. QBill never requests `READ_MEDIA_IMAGES` or `READ_EXTERNAL_STORAGE`.
- **MediaStore Downloads:** Used only when you save a bill split summary card PNG into `Downloads/QBill`.

## 3. Advertising & In-App Purchases
- **Google AdMob (`AD_ID`):** Optional rewarded video ads allow free users to unlock extra daily AI bill scans, subject to Google UMP consent.
- **Google Play Billing:** Optional one-time lifetime Pro upgrade (`qbill_pro_lifetime`) is processed securely by Google Play Billing.
