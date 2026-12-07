package com.pmdeveloper.qbill;

import com.pmdeveloper.qbill.BillModels.BillItem;
import com.pmdeveloper.qbill.BillModels.BillSession;
import com.pmdeveloper.qbill.BillModels.Diner;
import com.pmdeveloper.qbill.BillModels.DinerShare;
import com.pmdeveloper.qbill.BillModels.SplitResult;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure-Java Thai/English restaurant receipt parser, proportional SC/VAT split calculator,
 * and clean LINE group summary formatter.
 */
public final class BillCore {
    private static final Pattern TRAILING_PRICE = Pattern.compile(
            "^(.*?)\\s+(?:฿|THB|B)?\\s*([0-9]{1,3}(?:,[0-9]{3})*(?:\\.[0-9]{1,2})?|[0-9]+(?:\\.[0-9]{1,2})?)\\s*(?:\\.-|฿|THB|บาท)?$",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern PREFIX_QTY = Pattern.compile("^([0-9]{1,2})\\s*[xX*]\\s+(.+)$");
    private static final Pattern SUFFIX_QTY = Pattern.compile("^(.+?)\\s+[xX*]\\s*([0-9]{1,2})$");

    private static final Pattern IGNORE_LINE = Pattern.compile(
            "(?i)(total|sub\\s*total|net\\s*total|grand\\s*total|balance|cash|change|promptpay|vat|tax|service|sc\\s*10|discount|receipt|invoice|tax\\s*id|pos|table|guest|staff|cashier|date|time|tel|phone|thank|รวม|ยอด|สุทธิ|ภาษี|ค่าบริการ|ส่วนลด|เงินทอน|เงินสด|ใบเสร็จ|โต๊ะ|พนักงาน|ขอบคุณ)"
    );

    public static final class ParsedReceipt {
        public String restaurantName = "";
        public double serviceChargePct = 0.0;
        public double vatPct = 0.0;
        public boolean vatIncluded = false;
        public final List<BillItem> items = new ArrayList<>();
    }

    private BillCore() {}

    public static ParsedReceipt parseReceiptText(String rawOcr) {
        ParsedReceipt res = new ParsedReceipt();
        if (rawOcr == null || rawOcr.trim().isEmpty()) return res;

        String[] lines = rawOcr.replace("\r", "\n").split("\n");
        for (String rawLine : lines) {
            String line = rawLine.replaceAll("\\s+", " ").trim();
            if (line.length() < 3) continue;

            String lower = line.toLowerCase(Locale.US);
            if (lower.contains("service") || lower.contains("ค่าบริการ") || lower.contains("sc 10")) {
                if (lower.contains("10%")) res.serviceChargePct = 10.0;
                else if (res.serviceChargePct == 0.0) res.serviceChargePct = 10.0;
                continue;
            }
            if (lower.contains("vat") || lower.contains("ภาษี")) {
                if (lower.contains("incl") || lower.contains("included") || lower.contains("รวมvat") || lower.contains("รวมภาษี")) {
                    res.vatIncluded = true;
                } else if (res.vatPct == 0.0) {
                    res.vatPct = 7.0;
                }
                continue;
            }

            Matcher pm = TRAILING_PRICE.matcher(line);
            if (!pm.matches()) {
                if (res.restaurantName.isEmpty() && !line.matches(".*[0-9]{4,}.*") && line.length() <= 42) {
                    res.restaurantName = line;
                }
                continue;
            }

            String namePart = pm.group(1).trim();
            String numPart = pm.group(2).replace(",", "");
            double price;
            try {
                price = Double.parseDouble(numPart);
            } catch (NumberFormatException e) {
                continue;
            }
            if (price <= 0.0 || price > 250_000.0) continue;
            if (namePart.isEmpty() || IGNORE_LINE.matcher(namePart).find()) continue;
            if (namePart.matches("^[0-9:/\\-.]+$")) continue;

            int qty = 1;
            Matcher qPre = PREFIX_QTY.matcher(namePart);
            if (qPre.matches()) {
                qty = parseQtySafe(qPre.group(1));
                namePart = qPre.group(2).trim();
            } else {
                Matcher qSuf = SUFFIX_QTY.matcher(namePart);
                if (qSuf.matches()) {
                    namePart = qSuf.group(1).trim();
                    qty = parseQtySafe(qSuf.group(2));
                }
            }
            if (namePart.length() < 2) continue;

            res.items.add(new BillItem(UUID.randomUUID().toString(), namePart, qty, price));
        }
        return res;
    }

    private static int parseQtySafe(String s) {
        try {
            int q = Integer.parseInt(s.trim());
            return (q >= 1 && q <= 99) ? q : 1;
        } catch (NumberFormatException e) {
            return 1;
        }
    }

    public static SplitResult calculateShares(BillSession session) {
        if (session == null || session.diners.isEmpty()) {
            return new SplitResult(new ArrayList<>(), 0.0, 0.0, 0.0, 0.0);
        }

        Map<String, Double> subtotals = new HashMap<>();
        for (Diner d : session.diners) subtotals.put(d.id, 0.0);

        double itemsSubtotal = 0.0;
        for (BillItem item : session.items) {
            if (item == null || item.lineTotal <= 0.0) continue;
            List<String> validTargets = new ArrayList<>();
            for (String targetId : item.assignedDinerIds) {
                if (subtotals.containsKey(targetId)) validTargets.add(targetId);
            }
            if (validTargets.isEmpty()) {
                for (Diner d : session.diners) validTargets.add(d.id);
            }
            double perHead = item.lineTotal / validTargets.size();
            for (String did : validTargets) {
                subtotals.put(did, subtotals.get(did) + perHead);
            }
            itemsSubtotal += item.lineTotal;
        }

        double totalSc = 0.0;
        double totalVat = 0.0;
        double grandTotal = 0.0;
        List<DinerShare> shares = new ArrayList<>(session.diners.size());

        for (Diner d : session.diners) {
            double sub = subtotals.getOrDefault(d.id, 0.0);
            double discShare = (itemsSubtotal > 0.0 && session.discount > 0.0)
                    ? Math.min(sub, session.discount * (sub / itemsSubtotal))
                    : 0.0;
            double afterDisc = Math.max(0.0, sub - discShare);
            double sc = afterDisc * (Math.max(0.0, session.serviceChargePct) / 100.0);
            double vat = session.vatIncluded ? 0.0 : ((afterDisc + sc) * (Math.max(0.0, session.vatPct) / 100.0));
            double total = roundSatang(afterDisc + sc + vat);

            totalSc += sc;
            totalVat += vat;
            grandTotal += total;
            shares.add(new DinerShare(d, roundSatang(sub), roundSatang(sc), roundSatang(vat), roundSatang(discShare), total));
        }

        return new SplitResult(
                shares,
                roundSatang(itemsSubtotal),
                roundSatang(totalSc),
                roundSatang(totalVat),
                roundSatang(grandTotal)
        );
    }

    public static String formatLineSummaryText(BillSession session, SplitResult res, boolean isThai) {
        if (session == null || res == null) return "";
        StringBuilder sb = new StringBuilder();
        String title = (session.restaurantName == null || session.restaurantName.trim().isEmpty())
                ? (isThai ? "สรุปหารบิล" : "Bill Split")
                : session.restaurantName.trim();
        sb.append(title).append('\n');
        sb.append(isThai ? "ยอดรวมทั้งหมด: " : "Grand Total: ")
                .append(String.format(Locale.US, "฿%,.2f", res.grandTotal)).append('\n');
        if (res.totalServiceCharge > 0 || res.totalVat > 0) {
            sb.append(String.format(Locale.US, "(SC %.0f%%: ฿%,.2f | VAT %.0f%%: ฿%,.2f)\n",
                    session.serviceChargePct, res.totalServiceCharge,
                    session.vatIncluded ? 0.0 : session.vatPct, res.totalVat));
        }
        sb.append("----------------\n");
        for (DinerShare s : res.shares) {
            String status = s.diner.paid ? (isThai ? " [จ่ายแล้ว]" : " [Paid]") : "";
            sb.append("- ").append(s.diner.name).append(": ")
                    .append(String.format(Locale.US, "฿%,.2f", s.total)).append(status).append('\n');
        }
        String pp = PromptPayQr.normalizeDisplayId(session.promptPayId);
        if (!pp.isEmpty()) {
            sb.append("----------------\nPromptPay: ").append(pp);
        }
        return sb.toString().trim();
    }

    private static double roundSatang(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}
