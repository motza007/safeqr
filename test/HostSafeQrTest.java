import com.pmdeveloper.safeqr.QrAuditCore;
import com.pmdeveloper.safeqr.QrAuditCore.AuditResult;
import com.pmdeveloper.safeqr.QrAuditCore.Verdict;

public class HostSafeQrTest {
    private static void check(boolean c, String m) { if (!c) throw new AssertionError("FAILED: " + m); }
    public static void main(String[] args) {
        // 1. Build PromptPay EMVCo & verify valid CRC-16 + masked recipient
        String pp = QrAuditCore.buildPromptPayPayload("0812345678", "150.00");
        check(QrAuditCore.verifyCrc16(pp), "generated PromptPay CRC valid");
        AuditResult ar = QrAuditCore.auditPayload(pp);
        check(ar.verdict == Verdict.SAFE && "150.00 THB".equals(ar.amountThb), "PromptPay parsed cleanly");

        // 2. Tampered CRC triggers DANGER
        String tampered = pp.substring(0, pp.length() - 2) + "00";
        check(QrAuditCore.auditPayload(tampered).verdict == Verdict.DANGER, "tampered CRC detected");

        // 3. Phishing IP / .apk link triggers DANGER, clean HTTPS passes
        check(QrAuditCore.auditPayload("http://192.168.1.50/app.apk").verdict == Verdict.DANGER, "IP+APK flagged DANGER");
        check(QrAuditCore.auditPayload("https://motza007.github.io").verdict == Verdict.SAFE, "clean HTTPS verified");

        // 4. Wi-Fi & Free/Pro mint gate
        check("WIFI:T:WPA;S:Cafe;P:1234;;".equals(QrAuditCore.buildWifiPayload("Cafe", "1234")), "Wi-Fi payload");
        check(!QrAuditCore.requiresUnlockForMint(0, 1, false), "PromptPay free");
        check(QrAuditCore.requiresUnlockForMint(2, 0, false), "URL QR card requires Pro");

        System.out.println("HostSafeQrTest: ALL 4 TESTS PASSED");
    }
}
