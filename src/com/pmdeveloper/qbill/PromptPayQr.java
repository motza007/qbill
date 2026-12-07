package com.pmdeveloper.qbill;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * Pure-Java Standards-Compliant EMVCo Thai PromptPay QR Payload Generator (AID A000000677010111)
 * with exact CRC-16/CCITT-FALSE checksum (poly 0x1021, init 0xFFFF).
 */
public final class PromptPayQr {
    private PromptPayQr() {}

    public static String normalizeDigits(String raw) {
        if (raw == null) return "";
        return raw.replaceAll("[^0-9]", "");
    }

    public static String normalizeDisplayId(String raw) {
        String d = normalizeDigits(raw);
        if (d.length() == 12 && d.startsWith("0066")) {
            return "0" + d.substring(4);
        }
        return d;
    }

    public static boolean isValidTarget(String raw) {
        String d = normalizeDigits(raw);
        return (d.length() == 10 && d.startsWith("0"))
                || (d.length() == 12 && d.startsWith("0066"))
                || d.length() == 13;
    }

    public static String buildPayload(String promptPayId, double amountThb) {
        String digits = normalizeDigits(promptPayId);
        if (digits.isEmpty()) return "";

        String subTag;
        String formattedId;
        if (digits.length() == 10 && digits.startsWith("0")) {
            subTag = "01";
            formattedId = "0066" + digits.substring(1);
        } else if (digits.length() == 12 && digits.startsWith("0066")) {
            subTag = "01";
            formattedId = digits;
        } else if (digits.length() == 13) {
            subTag = "02";
            formattedId = digits;
        } else {
            return "";
        }

        StringBuilder sb = new StringBuilder();
        sb.append(tlv("00", "01"));
        sb.append(tlv("01", amountThb > 0.004 ? "12" : "11"));

        String merchantAccount = tlv("00", "A000000677010111") + tlv(subTag, formattedId);
        sb.append(tlv("29", merchantAccount));
        sb.append(tlv("53", "764")); // THB ISO 4217
        if (amountThb > 0.004) {
            sb.append(tlv("54", String.format(Locale.US, "%.2f", amountThb)));
        }
        sb.append(tlv("58", "TH"));
        sb.append("6304");

        int crc = crc16CcittFalse(sb.toString().getBytes(StandardCharsets.US_ASCII));
        sb.append(String.format(Locale.US, "%04X", crc));
        return sb.toString();
    }

    public static int crc16CcittFalse(byte[] bytes) {
        int crc = 0xFFFF;
        for (byte b : bytes) {
            crc ^= ((b & 0xFF) << 8);
            for (int bit = 0; bit < 8; bit++) {
                if ((crc & 0x8000) != 0) crc = ((crc << 1) ^ 0x1021) & 0xFFFF;
                else crc = (crc << 1) & 0xFFFF;
            }
        }
        return crc & 0xFFFF;
    }

    private static String tlv(String tag, String value) {
        return tag + String.format(Locale.US, "%02d", value.length()) + value;
    }
}
