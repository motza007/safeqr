package com.pmdeveloper.safeqr;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.pmdeveloper.safeqr.QrAuditCore.AuditResult;
import com.pmdeveloper.safeqr.QrAuditCore.Verdict;
import com.pmdeveloper.safeqr.SafeQrViews.AuroraBackdropView;
import com.pmdeveloper.safeqr.SafeQrViews.SafetyShieldView;

public class MainActivity extends Activity {

    private static final int REQ_PICK_QR_IMG = 731;

    private SatinTheme theme;
    private boolean isThai;
    private ProEntitlementManager proManager;
    private AdMobRewardedManager adManager;

    private int activeTab = 0; // 0=Audit, 1=Mint QR
    private int mintMode = 0;  // 0=PromptPay, 1=Wi-Fi, 2=Custom Link
    private int mintedCount = 0;
    private AuditResult lastAudit;
    private Bitmap previewCardBmp;
    private Uri lastShareUri;

    private EditText auditInput;
    private EditText mintField1;
    private EditText mintField2;
    private EditText mintTitleField;
    private final Handler mintHandler = new Handler(Looper.getMainLooper());
    private final Runnable mintRunnable = this::renderMintPreview;
    private SafetyShieldView shieldView;
    private TextView findingsTv;
    private ImageView mintedPreview;
    private TextView statusPill;
    private AlertDialog unlockDialog;
    private long lastUnlockMs = 0L;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);

        adManager = new AdMobRewardedManager(this);
        proManager = new ProEntitlementManager(this, (isPro, p, msg) -> {
            if (msg != null) Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
            refreshTopPill();
        });
        adManager.initAndRequestConsent(this);

        // Pre-seed valid PromptPay demo audit
        lastAudit = QrAuditCore.auditPayload(QrAuditCore.buildPromptPayPayload("0812345678", "250.00"));
        rebuildUi();
    }

    private void rebuildUi() {
        isThai = AppLang.isThai(this);
        boolean dark = AppLang.isDark(this);
        theme = new SatinTheme(dark);

        Window w = getWindow();
        w.setStatusBarColor(theme.surfaceBg);
        w.setNavigationBarColor(theme.surfaceBg);
        View decor = w.getDecorView();
        int flags = decor.getSystemUiVisibility();
        if (dark) flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        else flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        decor.setSystemUiVisibility(flags);

        FrameLayout root = new FrameLayout(this);
        root.addView(new AuroraBackdropView(this, theme),
                new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        int pad = SatinTheme.dp(this, 14f);
        outer.setPadding(pad, SatinTheme.dp(this, 36f), pad, SatinTheme.dp(this, 22f));

        outer.addView(buildTopBar());
        outer.addView(buildTabs());
        outer.addView(activeTab == 0 ? buildAuditBody() : buildMintBody(),
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        outer.addView(buildDock());

        root.addView(outer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(root);
        refreshTopPill();
        if (activeTab == 0) renderAuditView();
        else renderMintPreview();
    }

    private LinearLayout buildTopBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = SatinTheme.dp(this, 8f);
        bar.setLayoutParams(lp);

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.ic_app_logo_3d);
        LinearLayout.LayoutParams lLp = new LinearLayout.LayoutParams(SatinTheme.dp(this, 36f), SatinTheme.dp(this, 36f));
        lLp.rightMargin = SatinTheme.dp(this, 9f);
        bar.addView(logo, lLp);

        TextView title = new TextView(this);
        title.setText("SafeQR");
        title.setTextColor(theme.ink);
        title.setTextSize(19f);
        title.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.BOLD));
        bar.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        statusPill = new TextView(this);
        statusPill.setTextColor(theme.ink);
        statusPill.setTextSize(11.5f);
        statusPill.setBackground(theme.pillDrawable(this, false));
        statusPill.setPadding(SatinTheme.dp(this, 10f), SatinTheme.dp(this, 5f), SatinTheme.dp(this, 10f), SatinTheme.dp(this, 5f));
        statusPill.setOnClickListener(v -> showUnlockDialog());
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sLp.rightMargin = SatinTheme.dp(this, 8f);
        bar.addView(statusPill, sLp);

        FrameLayout menuBtn = new FrameLayout(this);
        menuBtn.setBackground(theme.pillDrawable(this, false));
        int sz = SatinTheme.dp(this, 42f);
        ImageView mIc = new ImageView(this);
        mIc.setImageResource(R.drawable.ic_menu);
        mIc.setColorFilter(theme.ink);
        menuBtn.addView(mIc, new FrameLayout.LayoutParams(SatinTheme.dp(this, 22f), SatinTheme.dp(this, 22f), Gravity.CENTER));
        menuBtn.setOnClickListener(this::openOverflowMenu);
        bar.addView(menuBtn, new LinearLayout.LayoutParams(sz, sz));
        return bar;
    }

    private LinearLayout buildTabs() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rLp.bottomMargin = SatinTheme.dp(this, 8f);
        row.setLayoutParams(rLp);

        String[] lbls = isThai ? new String[]{"ตรวจสอบ QR", "สร้างการ์ด QR ถาวร"} : new String[]{"Audit QR", "Mint QR Card"};
        for (int i = 0; i < 2; i++) {
            final int idx = i;
            boolean sel = activeTab == i;
            TextView tv = new TextView(this);
            tv.setText(lbls[i]);
            tv.setGravity(Gravity.CENTER);
            tv.setTextSize(12.5f);
            tv.setTextColor(sel ? 0xFFFFFFFF : theme.ink);
            tv.setBackground(theme.pillDrawable(this, sel));
            tv.setPadding(SatinTheme.dp(this, 10f), SatinTheme.dp(this, 8f), SatinTheme.dp(this, 10f), SatinTheme.dp(this, 8f));
            tv.setOnClickListener(v -> { activeTab = idx; rebuildUi(); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i == 0) lp.rightMargin = SatinTheme.dp(this, 6f);
            row.addView(tv, lp);
        }
        return row;
    }

    private LinearLayout buildAuditBody() {
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);

        LinearLayout shCard = new LinearLayout(this);
        shCard.setOrientation(LinearLayout.VERTICAL);
        shCard.setBackground(theme.cardDrawable(this, 18f));
        shCard.setPadding(SatinTheme.dp(this, 10f), SatinTheme.dp(this, 10f), SatinTheme.dp(this, 10f), SatinTheme.dp(this, 10f));
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, SatinTheme.dp(this, 140f));
        sLp.bottomMargin = SatinTheme.dp(this, 8f);
        shCard.setLayoutParams(sLp);
        shieldView = new SafetyShieldView(this, theme);
        shCard.addView(shieldView, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        body.addView(shCard);

        LinearLayout detCard = new LinearLayout(this);
        detCard.setOrientation(LinearLayout.VERTICAL);
        detCard.setBackground(theme.cardDrawable(this, 16f));
        int p = SatinTheme.dp(this, 12f);
        detCard.setPadding(p, p, p, p);
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        dLp.bottomMargin = SatinTheme.dp(this, 8f);
        detCard.setLayoutParams(dLp);

        ScrollView sv = new ScrollView(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        findingsTv = new TextView(this);
        findingsTv.setTextColor(theme.ink);
        findingsTv.setTextSize(13.5f);
        findingsTv.setLineSpacing(SatinTheme.dp(this, 4f), 1.0f);
        col.addView(findingsTv);

        auditInput = styleInputBox(AppLang.t(isThai, "วางลิงก์หรือสตริง QR เพื่อตรวจความเสี่ยง...", "Paste URL or raw QR payload to inspect..."));
        col.addView(auditInput);
        sv.addView(col);
        detCard.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        body.addView(detCard);
        return body;
    }

    private EditText styleInputBox(String hint) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setTextColor(theme.ink);
        et.setHintTextColor(theme.muted);
        et.setTextSize(13f);
        et.setSingleLine(true);
        et.setBackground(theme.inputBoxDrawable(this));
        et.setPadding(SatinTheme.dp(this, 10f), SatinTheme.dp(this, 8f),
                SatinTheme.dp(this, 10f), SatinTheme.dp(this, 8f));
        et.setMinimumHeight(SatinTheme.dp(this, 40f));
        return et;
    }

    private LinearLayout buildMintBody() {
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);

        LinearLayout modeRow = new LinearLayout(this);
        modeRow.setOrientation(LinearLayout.HORIZONTAL);
        String[] mNames = isThai ? new String[]{"พร้อมเพย์", "Wi-Fi", "ลิงก์ [PRO]"} : new String[]{"PromptPay", "Wi-Fi", "URL [PRO]"};
        for (int i = 0; i < 3; i++) {
            final int mi = i;
            boolean sel = mintMode == i;
            TextView tv = new TextView(this);
            tv.setText(mNames[i]);
            tv.setTextSize(12f);
            tv.setGravity(Gravity.CENTER);
            tv.setTextColor(sel ? 0xFFFFFFFF : theme.ink);
            tv.setBackground(theme.pillDrawable(this, sel));
            tv.setPadding(SatinTheme.dp(this, 8f), SatinTheme.dp(this, 6f), SatinTheme.dp(this, 8f), SatinTheme.dp(this, 6f));
            tv.setOnClickListener(v -> { mintMode = mi; rebuildUi(); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i < 2) lp.rightMargin = SatinTheme.dp(this, 6f);
            modeRow.addView(tv, lp);
        }
        LinearLayout.LayoutParams mrLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mrLp.bottomMargin = SatinTheme.dp(this, 8f);
        body.addView(modeRow, mrLp);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(theme.cardDrawable(this, 16f));
        int p = SatinTheme.dp(this, 10f);
        card.setPadding(p, p, p, p);
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        cLp.bottomMargin = SatinTheme.dp(this, 8f);
        card.setLayoutParams(cLp);

        LinearLayout rowInputs = new LinearLayout(this);
        rowInputs.setOrientation(LinearLayout.HORIZONTAL);

        mintField1 = styleInputBox(mintMode == 0
                ? AppLang.t(isThai, "เบอร์ / เลขพร้อมเพย์", "PromptPay ID / Phone")
                : (mintMode == 1 ? AppLang.t(isThai, "ชื่อ Wi-Fi (SSID)", "Wi-Fi SSID")
                        : AppLang.t(isThai, "ลิงก์ https://...", "Target URL")));
        mintField1.setText(mintMode == 0 ? "0812345678" : (mintMode == 1 ? "Studio_Guest_5G" : "https://motza007.github.io"));
        LinearLayout.LayoutParams f1Lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.2f);
        f1Lp.rightMargin = SatinTheme.dp(this, 6f);
        rowInputs.addView(mintField1, f1Lp);

        mintField2 = styleInputBox(mintMode == 0
                ? AppLang.t(isThai, "ราคา (บาท)", "Amount THB")
                : (mintMode == 1 ? AppLang.t(isThai, "รหัสผ่าน Wi-Fi", "Password")
                        : AppLang.t(isThai, "ข้อความล่างการ์ด", "Footer Note")));
        mintField2.setText(mintMode == 0 ? "199.00" : (mintMode == 1 ? "welcome2026" : ""));
        LinearLayout.LayoutParams f2Lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        rowInputs.addView(mintField2, f2Lp);
        card.addView(rowInputs);

        mintTitleField = styleInputBox(AppLang.t(isThai,
                "ข้อความบนการ์ด (ชื่อร้าน / สินค้า / หมายเหตุ)",
                "Card Text (Shop / Product / Label)"));
        LinearLayout.LayoutParams f3Lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        f3Lp.topMargin = SatinTheme.dp(this, 6f);
        f3Lp.bottomMargin = SatinTheme.dp(this, 6f);
        card.addView(mintTitleField, f3Lp);

        TextWatcher liveMint = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) {}
            @Override public void afterTextChanged(Editable s) {
                mintHandler.removeCallbacks(mintRunnable);
                mintHandler.postDelayed(mintRunnable, 160L);
            }
        };
        mintField1.addTextChangedListener(liveMint);
        mintField2.addTextChangedListener(liveMint);
        mintTitleField.addTextChangedListener(liveMint);

        mintedPreview = new ImageView(this);
        mintedPreview.setScaleType(ImageView.ScaleType.FIT_CENTER);
        card.addView(mintedPreview, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        body.addView(card);
        return body;
    }

    private LinearLayout buildDock() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        if (activeTab == 0) {
            LinearLayout pickBtn = theme.buildSatinButton(this, R.drawable.ic_photo,
                    AppLang.t(isThai, "สแกนจากรูป", "Scan Image"), false);
            LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp1.rightMargin = SatinTheme.dp(this, 8f);
            pickBtn.setOnClickListener(v -> pickQrImage());
            row.addView(pickBtn, lp1);

            LinearLayout checkBtn = theme.buildSatinButton(this, R.drawable.ic_shield,
                    AppLang.t(isThai, "ตรวจข้อความ", "Audit Text"), true);
            checkBtn.setOnClickListener(v -> {
                String txt = auditInput != null ? auditInput.getText().toString() : "";
                if (txt.trim().isEmpty()) {
                    Toast.makeText(this, AppLang.t(isThai, "วางลิงก์หรือเลือกภาพ QR ก่อน", "Paste text or pick a QR image"), Toast.LENGTH_SHORT).show();
                    return;
                }
                lastAudit = QrAuditCore.auditPayload(txt);
                renderAuditView();
            });
            row.addView(checkBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        } else {
            LinearLayout prevBtn = theme.buildSatinButton(this, R.drawable.ic_qr,
                    AppLang.t(isThai, "อัปเดต QR", "Refresh QR"), false);
            LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp1.rightMargin = SatinTheme.dp(this, 8f);
            prevBtn.setOnClickListener(v -> renderMintPreview());
            row.addView(prevBtn, lp1);

            LinearLayout saveBtn = theme.buildSatinButton(this, R.drawable.ic_save,
                    AppLang.t(isThai, "บันทึก PNG", "Save Card"), true);
            saveBtn.setOnClickListener(v -> saveMintedCard());
            row.addView(saveBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        return row;
    }

    private void pickQrImage() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("image/*");
        startActivityForResult(i, REQ_PICK_QR_IMG);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_PICK_QR_IMG && res == RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();
            new Thread(() -> {
                try {
                    String payload = QrBitmapHelper.decodeQrFromUri(this, uri);
                    AuditResult ar = QrAuditCore.auditPayload(payload);
                    runOnUiThread(() -> {
                        lastAudit = ar;
                        if (auditInput != null) auditInput.setText(payload);
                        renderAuditView();
                    });
                } catch (Throwable t) {
                    runOnUiThread(() -> Toast.makeText(this,
                            AppLang.t(isThai, "ไม่พบ QR Code ในภาพที่เลือก", "No QR found in image"),
                            Toast.LENGTH_SHORT).show());
                }
            }, "QrDecode").start();
        }
    }

    private void renderAuditView() {
        if (lastAudit == null) return;
        if (shieldView != null) {
            String title = lastAudit.verdict == Verdict.DANGER ? "DANGER" : (lastAudit.verdict == Verdict.CAUTION ? "CAUTION" : "SAFE");
            shieldView.update(lastAudit.verdict, title, isThai ? lastAudit.summaryTh : lastAudit.summaryEn);
        }
        if (findingsTv != null) {
            StringBuilder sb = new StringBuilder();
            sb.append(isThai ? lastAudit.summaryTh : lastAudit.summaryEn).append("\n\n");
            java.util.List<String> list = isThai ? lastAudit.findingsTh : lastAudit.findingsEn;
            for (String f : list) sb.append("• ").append(f).append("\n");
            findingsTv.setText(sb.toString().trim());
        }
    }

    private void renderMintPreview() {
        if (mintedPreview == null || mintField1 == null || mintField2 == null) return;
        String v1 = mintField1.getText().toString().trim();
        String v2 = mintField2.getText().toString().trim();
        String customText = mintTitleField != null ? mintTitleField.getText().toString().trim() : "";
        String payload = mintMode == 0
                ? QrAuditCore.buildPromptPayPayload(v1, v2)
                : (mintMode == 1 ? QrAuditCore.buildWifiPayload(v1, v2) : v1);
        String cardTitle = !customText.isEmpty()
                ? customText
                : (mintMode == 0 ? "PromptPay QR" : (mintMode == 1 ? "Wi-Fi Access" : "Web QR"));
        String sub;
        if (mintMode == 0) {
            sub = !v2.isEmpty() ? (v2 + " THB") : (!customText.isEmpty() ? "PromptPay QR" : v1);
        } else if (mintMode == 1) {
            sub = "SSID: " + v1;
        } else {
            sub = !v2.isEmpty() ? v2 : "SafeQR Permanent";
        }
        new Thread(() -> {
            try {
                Bitmap b = QrBitmapHelper.mintStyledQrCard(payload, cardTitle, sub, theme.accentStart);
                runOnUiThread(() -> {
                    if (previewCardBmp != null && !previewCardBmp.isRecycled()) previewCardBmp.recycle();
                    previewCardBmp = b;
                    mintedPreview.setImageBitmap(b);
                });
            } catch (Throwable ignored) {}
        }, "QrMint").start();
    }

    private void saveMintedCard() {
        if (QrAuditCore.requiresUnlockForMint(mintMode, mintedCount, proManager.hasProAccess())) {
            showUnlockDialog();
            return;
        }
        if (previewCardBmp == null) { renderMintPreview(); return; }
        new Thread(() -> {
            try {
                Uri share = QrBitmapHelper.saveCardPng(this, previewCardBmp);
                runOnUiThread(() -> {
                    mintedCount++;
                    lastShareUri = share;
                    Toast.makeText(this, AppLang.t(isThai, "บันทึก QR ลง Pictures/SafeQR แล้ว", "Saved PNG to Pictures/SafeQR"), Toast.LENGTH_LONG).show();
                    Intent s = new Intent(Intent.ACTION_SEND);
                    s.setType("image/png");
                    s.putExtra(Intent.EXTRA_STREAM, share);
                    s.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    startActivity(Intent.createChooser(s, "Share SafeQR Card"));
                });
            } catch (Throwable t) {
                runOnUiThread(() -> Toast.makeText(this, "Save failed: " + t.getMessage(), Toast.LENGTH_SHORT).show());
            }
        }).start();
    }

    private void openOverflowMenu(View anchor) {
        PopupMenu pm = new PopupMenu(this, anchor);
        pm.getMenu().add(0, 1, 0, AppLang.t(isThai, "เปลี่ยนภาษา: ไทย / EN", "Language: EN / ไทย"));
        pm.getMenu().add(0, 2, 1, AppLang.t(isThai, "สลับธีม: กลางคืน / สว่าง", "Toggle Dark / Light"));
        pm.getMenu().add(0, 3, 2, AppLang.t(isThai, "ปลดล็อก SafeQR Pro (" + proManager.getPriceLabel(true) + ")",
                "Unlock SafeQR Pro (" + proManager.getPriceLabel(false) + ")"));
        pm.getMenu().add(0, 4, 3, AppLang.t(isThai, "กู้คืนการซื้อ (Restore)", "Restore Purchase"));
        pm.setOnMenuItemClickListener(it -> {
            switch (it.getItemId()) {
                case 1: AppLang.toggleLang(this); rebuildUi(); return true;
                case 2: AppLang.toggleDark(this); rebuildUi(); return true;
                case 3: showUnlockDialog(); return true;
                case 4: proManager.restorePurchases(true); return true;
                default: return false;
            }
        });
        pm.show();
    }

    private void showUnlockDialog() {
        if (proManager.isPro()) { Toast.makeText(this, "SafeQR Pro active", Toast.LENGTH_SHORT).show(); return; }
        if (unlockDialog != null && unlockDialog.isShowing()) return;
        long now = System.currentTimeMillis();
        if (now - lastUnlockMs < 600L) return;
        lastUnlockMs = now;
        String price = proManager.getPriceLabel(isThai);
        unlockDialog = new AlertDialog.Builder(this)
                .setTitle(AppLang.t(isThai, "ปลดล็อกสร้าง QR ไม่จำกัด & การ์ดลิงก์ร้านค้า", "Unlock Unlimited Brand & URL QR Cards"))
                .setMessage(AppLang.t(isThai,
                        "ฟรีตรวจ PromptPay/Wi-Fi/URL และสร้าง 3 การ์ด • ดูโฆษณาสั้นเพื่อใช้ Pro 24 ชม. หรือซื้อถาวร " + price,
                        "Free unlimited QR audit + 3 cards • Watch 1 short ad for 24h Pro or unlock forever " + price))
                .setNegativeButton(AppLang.t(isThai, "ซื้อถาวร " + price, "Unlock Pro " + price), (d, w) -> {
                    d.dismiss();
                    proManager.launchPurchaseFlow(this, isThai);
                })
                .setPositiveButton(AppLang.t(isThai, "ดูโฆษณา 24 ชม.", "Watch Ad (24h)"), (d, w) -> {
                    d.dismiss();
                    adManager.showRewarded(this, new AdMobRewardedManager.RewardCallback() {
                        @Override public void onRewardGranted() {
                            runOnUiThread(() -> {
                                if (unlockDialog != null && unlockDialog.isShowing()) unlockDialog.dismiss();
                                proManager.grant24hPass();
                                Toast.makeText(MainActivity.this, AppLang.t(isThai, "ปลดล็อก Pro 24 ชม. แล้ว", "Pro 24h Pass Active"), Toast.LENGTH_SHORT).show();
                                rebuildUi();
                            });
                        }
                        @Override public void onAdUnavailable() {
                            runOnUiThread(() -> {
                                if (unlockDialog != null && unlockDialog.isShowing()) unlockDialog.dismiss();
                                Toast.makeText(MainActivity.this, AppLang.t(isThai, "โฆษณากำลังโหลด โปรดลองอีกครั้ง", "Ad loading"), Toast.LENGTH_SHORT).show();
                            });
                        }
                    });
                })
                .create();
        unlockDialog.setOnDismissListener(d -> unlockDialog = null);
        unlockDialog.show();
    }

    private void refreshTopPill() {
        if (statusPill == null) return;
        if (proManager.isPro()) statusPill.setText("PRO");
        else if (proManager.hasProAccess()) statusPill.setText("24H PRO");
        else statusPill.setText(AppLang.t(isThai, "ออฟไลน์", "Offline"));
    }

    @Override
    protected void onDestroy() {
        if (previewCardBmp != null && !previewCardBmp.isRecycled()) previewCardBmp.recycle();
        if (proManager != null) proManager.destroy();
        super.onDestroy();
    }
}
