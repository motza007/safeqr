package com.pmdeveloper.safeqr;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Pure-Java PromptPay EMVCo TLV parser, CCITT-FALSE CRC-16 verifier/generator,
 * anti-phishing URL heuristics, and permanent Wi-Fi/Shop QR builder (host-testable).
 */
public final class QrAuditCore {

    public enum Verdict { SAFE, CAUTION, DANGER }

    public static final class AuditResult {
        public Verdict verdict = Verdict.SAFE;
        public String kind = "TEXT"; // PROMPTPAY, URL, WIFI, TEXT
        public String summaryEn = "";
        public String summaryTh = "";
        public final List<String> findingsEn = new ArrayList<>();
        public final List<String> findingsTh = new ArrayList<>();
        public boolean crcValid = true;
        public String recipientMasked = "";
        public String amountThb = "";
    }

    private QrAuditCore() {}

    public static AuditResult auditPayload(String raw) {
        AuditResult r = new AuditResult();
        String s = raw == null ? "" : raw.trim();
        if (s.isEmpty()) {
            r.verdict = Verdict.CAUTION;
            r.summaryEn = "Empty QR payload";
            r.summaryTh = "ไม่มีข้อมูล QR";
            return r;
        }
        if (s.startsWith("000201") && s.contains("6304")) {
            return auditEmvcoPromptPay(s);
        }
        if (s.startsWith("WIFI:")) {
            r.kind = "WIFI";
            r.verdict = Verdict.SAFE;
            r.summaryEn = "Offline Wi-Fi Auto-Join QR";
            r.summaryTh = "QR เชื่อมต่อ Wi-Fi ปลอดภัย";
            r.findingsEn.add("Standard offline WPA/WEP network credential");
            r.findingsTh.add("ใช้ต่อ Wi-Fi ในเครื่องโดยไม่เปิดเว็บภายนอก");
            return r;
        }
        if (s.startsWith("http://") || s.startsWith("https://")) {
            return auditUrl(s);
        }
        r.kind = "TEXT";
        r.verdict = Verdict.SAFE;
        r.summaryEn = "Plain Text QR";
        r.summaryTh = "ข้อความธรรมดา";
        r.findingsEn.add("Contains plain text only (no executable link)");
        r.findingsTh.add("เป็นข้อความทั่วไป ไม่มีลิงก์อันตราย");
        return r;
    }

    private static AuditResult auditEmvcoPromptPay(String s) {
        AuditResult r = new AuditResult();
        r.kind = "PROMPTPAY";
        r.crcValid = verifyCrc16(s);
        Map<String, String> tlvs = parseTlv(s);
        String p29 = tlvs.get("29");
        if (p29 != null) {
            Map<String, String> sub = parseTlv(p29);
            String phone = sub.get("01");
            String taxId = sub.get("02");
            String ewId = sub.get("03");
            if (phone != null) r.recipientMasked = maskPhone(phone);
            else if (taxId != null) r.recipientMasked = "Tax/ID: " + taxId;
            else if (ewId != null) r.recipientMasked = "e-Wallet: " + ewId;
        }
        String amt = tlvs.get("54");
        if (amt != null && !amt.isEmpty()) r.amountThb = amt + " THB";

        if (!r.crcValid) {
            r.verdict = Verdict.DANGER;
            r.summaryEn = "CRC-16 Mismatch! Tampered QR";
            r.summaryTh = "รหัส CRC-16 ผิดพลาด! QR อาจถูกแก้ไข";
            r.findingsEn.add("Do NOT transfer — checksum failed");
            r.findingsTh.add("ห้ามโอนเด็ดขาด เช็กซัม EMVCo ไม่ตรงกัน");
        } else {
            r.verdict = Verdict.SAFE;
            r.summaryEn = "Valid Thai PromptPay QR (CRC OK)";
            r.summaryTh = "PromptPay มาตรฐาน EMVCo (CRC ถูกต้อง)";
            if (!r.recipientMasked.isEmpty()) {
                r.findingsEn.add("Recipient: " + r.recipientMasked);
                r.findingsTh.add("ปลายทาง: " + r.recipientMasked);
            }
            if (!r.amountThb.isEmpty()) {
                r.findingsEn.add("Fixed Amount: " + r.amountThb);
                r.findingsTh.add("ระบุยอดโอน: " + r.amountThb);
            } else {
                r.findingsEn.add("Open amount (enter amount carefully in banking app)");
                r.findingsTh.add("QR แบบไม่ระบุยอด (ตรวจชื่อบัญชีในแอปธนาคารอีกครั้ง)");
            }
        }
        return r;
    }

    private static AuditResult auditUrl(String url) {
        AuditResult r = new AuditResult();
        r.kind = "URL";
        String low = url.toLowerCase(Locale.US);
        String host = "";
        try {
            URI u = new URI(url);
            host = u.getHost() != null ? u.getHost().toLowerCase(Locale.US) : "";
        } catch (Throwable ignored) {}

        int risk = 0;
        if (low.startsWith("http://")) {
            risk += 2;
            r.findingsEn.add("Unencrypted HTTP connection");
            r.findingsTh.add("ลิงก์ไม่เข้ารหัส (http://)");
        }
        if (host.startsWith("xn--") || host.matches("^\\d{1,3}(\\.\\d{1,3}){3}$")) {
            risk += 3;
            r.findingsEn.add("Suspicious IP address or Punycode domain");
            r.findingsTh.add("ตรวจพบ IP ตรงหรือโดเมนปลอมตัวอักษร (Punycode)");
        }
        if (host.contains("bit.ly") || host.contains("tinyurl") || host.contains("t.co") || host.endsWith(".apk")) {
            risk += 2;
            r.findingsEn.add("Shortened redirect link or direct APK file");
            r.findingsTh.add("ลิงก์ย่อปิดบังปลายทาง หรือชี้ไปไฟล์ .apk อันตราย");
        }
        if (low.endsWith(".apk") || low.contains("verify-bank") || low.contains("login-scb") || low.contains("kbank-")) {
            risk += 3;
            r.findingsEn.add("High-risk phishing pattern or sideload APK link");
            r.findingsTh.add("พบรูปแบบหลอกลวงธนาคาร/ดาวน์โหลด APK อันตราย!");
        }
        if (risk >= 3) {
            r.verdict = Verdict.DANGER;
            r.summaryEn = "HIGH RISK LINK (" + host + ")";
            r.summaryTh = "ลิงก์เสี่ยงสูง! (" + host + ")";
        } else if (risk >= 1) {
            r.verdict = Verdict.CAUTION;
            r.summaryEn = "Verify Domain Before Opening (" + host + ")";
            r.summaryTh = "ควรตรวจสอบโดเมนก่อนกด (" + host + ")";
        } else {
            r.verdict = Verdict.SAFE;
            r.summaryEn = "HTTPS Domain: " + host;
            r.summaryTh = "ลิงก์ HTTPS: " + host;
            r.findingsEn.add("No known phishing signatures found locally");
            r.findingsTh.add("ไม่พบรูปแบบหลอกลวงพื้นฐานในโดเมนนี้");
        }
        return r;
    }

    public static Map<String, String> parseTlv(String s) {
        Map<String, String> map = new HashMap<>();
        int i = 0;
        while (i + 4 <= s.length()) {
            String tag = s.substring(i, i + 2);
            int len;
            try { len = Integer.parseInt(s.substring(i + 2, i + 4)); }
            catch (NumberFormatException e) { break; }
            if (i + 4 + len > s.length()) break;
            String val = s.substring(i + 4, i + 4 + len);
            map.put(tag, val);
            i += 4 + len;
        }
        return map;
    }

    public static boolean verifyCrc16(String payload) {
        if (payload == null || payload.length() < 8) return false;
        int idx = payload.lastIndexOf("6304");
        if (idx < 0 || idx + 8 != payload.length()) return false;
        String body = payload.substring(0, idx + 4);
        String expected = payload.substring(idx + 4).toUpperCase(Locale.US);
        String computed = crc16Ccitt(body);
        return expected.equals(computed);
    }

    public static String buildPromptPayPayload(String phoneOrTax, String amountStr) {
        String cleanId = (phoneOrTax == null ? "" : phoneOrTax).replaceAll("[^0-9]", "");
        String targetTag;
        String formattedId;
        if (cleanId.length() == 10 && cleanId.startsWith("0")) {
            targetTag = "01";
            formattedId = "0066" + cleanId.substring(1);
        } else {
            targetTag = "02";
            formattedId = cleanId.isEmpty() ? "0000000000000" : cleanId;
        }
        String sub29 = tlv("00", "A000000677010111") + tlv(targetTag, formattedId);
        StringBuilder sb = new StringBuilder();
        sb.append(tlv("00", "01"));
        boolean hasAmt = amountStr != null && !amountStr.trim().isEmpty();
        sb.append(tlv("01", hasAmt ? "12" : "11"));
        sb.append(tlv("29", sub29));
        sb.append(tlv("53", "764"));
        if (hasAmt) sb.append(tlv("54", amountStr.trim()));
        sb.append(tlv("58", "TH"));
        String body = sb.toString() + "6304";
        return body + crc16Ccitt(body);
    }

    public static String buildWifiPayload(String ssid, String pass) {
        String s = ssid == null ? "GuestWiFi" : ssid.replace(";", "\\;");
        String p = pass == null ? "" : pass.replace(";", "\\;");
        return p.isEmpty()
                ? ("WIFI:T:nopass;S:" + s + ";;")
                : ("WIFI:T:WPA;S:" + s + ";P:" + p + ";;");
    }

    private static String tlv(String tag, String val) {
        String len = String.format(Locale.US, "%02d", val.length());
        return tag + len + val;
    }

    public static String crc16Ccitt(String input) {
        int crc = 0xFFFF;
        byte[] bytes = input.getBytes(StandardCharsets.UTF_8);
        for (byte b : bytes) {
            crc ^= (b & 0xFF) << 8;
            for (int bit = 0; bit < 8; bit++) {
                if ((crc & 0x8000) != 0) crc = ((crc << 1) ^ 0x1021) & 0xFFFF;
                else crc = (crc << 1) & 0xFFFF;
            }
        }
        return String.format(Locale.US, "%04X", crc & 0xFFFF);
    }

    private static String maskPhone(String p) {
        if (p.startsWith("0066") && p.length() >= 13) {
            String local = "0" + p.substring(4);
            return local.substring(0, 3) + "-XXX-" + local.substring(local.length() - 4);
        }
        return p;
    }

    public static boolean requiresUnlockForMint(int mintTypeIdx, int savedCardCount, boolean hasPro) {
        if (hasPro) return false;
        return mintTypeIdx == 2 || savedCardCount >= 3; // Custom Brand URL or >3 cards
    }
}
