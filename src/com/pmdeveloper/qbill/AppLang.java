package com.pmdeveloper.qbill;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * 1-Tap In-App Bilingual Localization Engine (EN / TH) with automatic system locale default.
 */
public final class AppLang {
    private static final String PREFS = "qbill_lang_prefs";
    private static final String KEY_LANG = "app_lang_code";
    private static final Map<String, String> TH = new HashMap<>();

    static {
        TH.put("PRO", "PRO");
        TH.put("Offline AI", "AI พร้อมใช้");
        TH.put("Menu", "เมนู");
        TH.put("Free: %d scans", "ฟรี: %d ครั้ง");

        TH.put("Dining Bill", "บิลร้านอาหาร");
        TH.put("Tap Scan Bill or Add Item", "แตะสแกนบิล หรือเพิ่มรายการอาหาร");
        TH.put("Scan Bill", "สแกนบิล");
        TH.put("Add Item", "เพิ่มรายการ");
        TH.put("SC 10%", "SC 10%");
        TH.put("VAT 7%", "VAT 7%");
        TH.put("Scanning receipt offline...", "กำลังสแกนบิลแบบออฟไลน์...");
        TH.put("Found %d items from receipt!", "พบ %d รายการจากใบเสร็จแล้ว!");
        TH.put("No prices detected — add items manually", "ไม่พบรายการราคา ลองเพิ่มรายการเองได้เลย");
        TH.put("Choose Receipt Photo", "เลือกรูปใบเสร็จ");
        TH.put("Take Receipt Photo", "ถ่ายรูปใบเสร็จ");
        TH.put("Pick From Gallery", "เลือกจากอัลบั้ม");

        TH.put("Items", "รายการ");
        TH.put("People", "คนหาร");
        TH.put("Pay QR", "QR รับเงิน");
        TH.put("All", "หารทุกคน");
        TH.put("Split evenly (All)", "หารเท่ากันทุกคน");
        TH.put("Me", "เรา");
        TH.put("Friend %d", "เพื่อน %d");

        TH.put("Edit Bill Title", "แก้ไขชื่อร้าน / มื้อ");
        TH.put("Restaurant or note", "ชื่อร้านอาหาร หรือบันทึกย่อ");
        TH.put("Edit Item", "แก้ไขรายการอาหาร");
        TH.put("Add Menu Item", "เพิ่มรายการอาหาร");
        TH.put("Item name", "ชื่อเมนู");
        TH.put("Price (THB)", "ราคา (บาท)");
        TH.put("Qty", "จำนวน");
        TH.put("Split With", "แบ่งจ่ายกับ");
        TH.put("Delete", "ลบ");
        TH.put("Cancel", "ยกเลิก");
        TH.put("Save", "บันทึก");

        TH.put("Add Friend", "เพิ่มคนหาร");
        TH.put("Friend Name", "ชื่อเพื่อน");
        TH.put("Paid", "จ่ายแล้ว");
        TH.put("Unpaid", "ยังไม่จ่าย");
        TH.put("Subtotal", "ค่าอาหาร");
        TH.put("New Bill", "บิลใหม่");

        TH.put("PromptPay ID (Phone 10-digit or ID 13-digit)", "พร้อมเพย์ (เบอร์ 10 หลัก หรือ บัตร 13 หลัก)");
        TH.put("Enter PromptPay ID above to generate QR", "กรอกพร้อมเพย์ด้านบนเพื่อสร้าง QR ทันที");
        TH.put("Whole Bill", "ยอดรวมทั้งบิล");
        TH.put("Share LINE Card PNG", "ส่งการ์ดหารบิลเข้า LINE");
        TH.put("Save Card PNG", "บันทึกรูปลงเครื่อง");
        TH.put("Copy LINE Summary", "คัดลอกสรุปส่ง LINE");
        TH.put("Copied summary to clipboard", "คัดลอกข้อความสรุปเข้าคลิปบอร์ดแล้ว");
        TH.put("Saved to Downloads/QBill/%s", "บันทึกรูปแล้วที่ Downloads/QBill/%s");

        TH.put("App Menu & Settings", "เมนูและการตั้งค่า");
        TH.put("Language: EN / TH (Switch)", "ภาษา: ไทย / English (สลับ)");
        TH.put("Theme: Switch Light / Dark", "ธีม: สลับโหมดสว่าง / มืด");
        TH.put("Watch Ad for +2 Free Scans", "ดูโฆษณารับสแกนฟรี +2 ครั้ง");
        TH.put("+2 Free Scans added!", "รับสิทธิ์สแกนฟรี +2 ครั้งแล้ว!");
        TH.put("Ad loading... please try again in a moment", "กำลังโหลดโฆษณา กรุณาลองอีกครั้ง");
        TH.put("Upgrade to QBill Pro (%s Lifetime)", "อัปเกรดเป็น QBill Pro (%s ตลอดชีพ)");
        TH.put("Restore Purchase", "กู้คืนการซื้อ (Restore)");
        TH.put("Privacy Policy (100% On-Device)", "นโยบายความเป็นส่วนตัว");
        TH.put("Upgrade to QBill Pro", "อัปเกรดเป็น QBill Pro");
        TH.put("Unlimited offline AI receipt scans + custom PromptPay QR split cards forever for a single %s purchase.", "สแกนบิลแยกเมนูออฟไลน์ไม่จำกัด พร้อมสร้างการ์ดหารบิล PromptPay QR ส่งเข้า LINE ตลอดชีพ จ่ายครั้งเดียว %s");
        TH.put("Unlock Pro (%s)", "ปลดล็อก Pro (%s)");
        TH.put("Watch Ad (+2 Scans)", "ดูโฆษณา (+2 ครั้ง)");
        TH.put("QBill Pro unlocked!", "ปลดล็อก QBill Pro เรียบร้อยแล้ว!");
        TH.put("Checking Play Store...", "กำลังเชื่อมต่อ Google Play Store...");
        TH.put("Play Store unavailable offline — check connection to buy or restore", "เชื่อมต่อ Play Store ไม่ได้ในขณะนี้ กรุณาตรวจสอบเน็ต");
        TH.put("Pro license restored!", "กู้คืนสิทธิ์ Pro เรียบร้อยแล้ว!");
        TH.put("No previous purchase found for this Google account", "ไม่พบประวัติการซื้อในบัญชี Google นี้");
        TH.put("Failed: %s", "ไม่สำเร็จ: %s");
    }

    private AppLang() {}

    public static boolean isThai(Context ctx) {
        if (ctx == null) return false;
        SharedPreferences sp = ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String saved = sp.getString(KEY_LANG, "");
        if ("th".equals(saved)) return true;
        if ("en".equals(saved)) return false;
        Locale loc = ctx.getResources().getConfiguration().getLocales().get(0);
        return loc != null && "th".equalsIgnoreCase(loc.getLanguage());
    }

    public static void toggleLanguage(Context ctx) {
        if (ctx == null) return;
        boolean nextThai = !isThai(ctx);
        ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString(KEY_LANG, nextThai ? "th" : "en").apply();
    }

    public static String t(Context ctx, String en) {
        if (!isThai(ctx)) return en;
        String th = TH.get(en);
        return th != null ? th : en;
    }

    public static String tf(Context ctx, String enFmt, Object... args) {
        return String.format(isThai(ctx) ? new Locale("th", "TH") : Locale.US, t(ctx, enFmt), args);
    }
}
