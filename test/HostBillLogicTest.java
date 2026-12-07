import com.pmdeveloper.qbill.BillCore;
import com.pmdeveloper.qbill.BillCore.ParsedReceipt;
import com.pmdeveloper.qbill.BillModels.BillItem;
import com.pmdeveloper.qbill.BillModels.BillSession;
import com.pmdeveloper.qbill.BillModels.Diner;
import com.pmdeveloper.qbill.BillModels.DinerShare;
import com.pmdeveloper.qbill.BillModels.SplitResult;
import com.pmdeveloper.qbill.PromptPayQr;

import java.nio.charset.StandardCharsets;

/**
 * Pure JDK host unit tests for EMVCo PromptPay QR CRC-16, Thai/EN receipt parsing,
 * and proportional item + Service Charge 10% + VAT 7% splitting.
 */
public final class HostBillLogicTest {
    private static int passed = 0;

    private static void check(boolean cond, String name) {
        if (!cond) throw new AssertionError("FAILED: " + name);
        passed++;
        System.out.println("PASS: " + name);
    }

    private static boolean near(double a, double b) {
        return Math.abs(a - b) < 0.02;
    }

    public static void main(String[] args) {
        // 1. EMVCo PromptPay Mobile (10-digit -> 0066xxxxxxxxx) + CRC-16/CCITT-FALSE
        String qrMobile = PromptPayQr.buildPayload("081-234-5678", 250.50);
        check(qrMobile.startsWith("000201010212"), "Dynamic PromptPay QR header valid");
        check(qrMobile.contains("0016A000000677010111"), "AID A000000677010111 present");
        check(qrMobile.contains("01130066812345678"), "Mobile formatted to 0066812345678");
        check(qrMobile.contains("5303764"), "THB currency 764");
        check(qrMobile.contains("5406250.50"), "Dynamic amount 250.50 encoded");
        check(qrMobile.contains("5802TH6304"), "Country TH + CRC tag present");
        String bodyForCrc = qrMobile.substring(0, qrMobile.length() - 4);
        String expectedCrc = String.format("%04X", PromptPayQr.crc16CcittFalse(bodyForCrc.getBytes(StandardCharsets.US_ASCII)));
        check(qrMobile.endsWith(expectedCrc), "Exact CRC-16/CCITT-FALSE checksum verified: " + expectedCrc);

        // 2. PromptPay 13-digit National/Tax ID static QR (tag 02, point-of-initiation 11)
        String qrTaxId = PromptPayQr.buildPayload("1100501234567", 0.0);
        check(qrTaxId.startsWith("000201010211"), "Static QR header valid");
        check(qrTaxId.contains("02131100501234567"), "13-digit Tax ID encoded in tag 02");
        check(!qrTaxId.contains("540"), "Static QR omits amount tag 54");

        // 3. Receipt OCR parser (Thai + English mixed lines, SC 10%, VAT 7%)
        String ocr = "MOJI BISTRO BANGKOK\n"
                + "2x Salmon Roll 320.00\n"
                + "ส้มตำปูปลาร้า 85.-\n"
                + "Iced Matcha x 2 ฿180\n"
                + "Sub Total 585.00\n"
                + "Service Charge 10% 58.50\n"
                + "VAT 7% 45.05\n"
                + "Grand Total 688.55\n";
        ParsedReceipt parsed = BillCore.parseReceiptText(ocr);
        check("MOJI BISTRO BANGKOK".equals(parsed.restaurantName), "Restaurant header extracted");
        check(parsed.items.size() == 3, "Parsed exact 3 food items ignoring totals");
        check(parsed.items.get(0).qty == 2 && near(parsed.items.get(0).lineTotal, 320.0), "Prefix 2x parsed");
        check("ส้มตำปูปลาร้า".equals(parsed.items.get(1).name) && near(parsed.items.get(1).lineTotal, 85.0), "Thai line parsed");
        check(parsed.items.get(2).qty == 2 && near(parsed.items.get(2).lineTotal, 180.0), "Suffix x2 + THB symbol parsed");
        check(near(parsed.serviceChargePct, 10.0) && near(parsed.vatPct, 7.0), "SC 10% & VAT 7% detected");

        // 4. Proportional split math (Shared item + Exclusive item + SC 10% + VAT 7%)
        BillSession s = new BillSession();
        s.restaurantName = "Moji Bistro";
        s.serviceChargePct = 10.0;
        s.vatPct = 7.0;
        s.vatIncluded = false;
        s.promptPayId = "0812345678";
        Diner d1 = new Diner("d1", "Me", true);
        Diner d2 = new Diner("d2", "Beam", false);
        s.diners.add(d1);
        s.diners.add(d2);

        BillItem shared = new BillItem("i1", "Shared Pizza", 1, 200.0); // assigned empty -> all (100 each)
        BillItem solo = new BillItem("i2", "Steak", 1, 100.0);
        solo.assignedDinerIds.add("d2"); // Beam only -> d1=100, d2=200
        s.items.add(shared);
        s.items.add(solo);

        SplitResult res = BillCore.calculateShares(s);
        check(near(res.itemsSubtotal, 300.0), "Items subtotal = 300.00");
        // d1: 100 * 1.10 * 1.07 = 117.70; d2: 200 * 1.10 * 1.07 = 235.40; total = 353.10
        DinerShare s1 = res.shares.get(0);
        DinerShare s2 = res.shares.get(1);
        check(near(s1.subtotal, 100.0) && near(s1.total, 117.70), "Diner 1 share exact: 117.70");
        check(near(s2.subtotal, 200.0) && near(s2.total, 235.40), "Diner 2 share exact: 235.40");
        check(near(res.grandTotal, 353.10), "Grand total exact: 353.10");

        String lineTxt = BillCore.formatLineSummaryText(s, res, true);
        check(lineTxt.contains("Moji Bistro") && lineTxt.contains("Beam: ฿235.40") && lineTxt.contains("0812345678"),
                "LINE summary text contains restaurant, share, and PromptPay ID");

        System.out.println("ALL " + passed + " TESTS PASSED");
    }
}
