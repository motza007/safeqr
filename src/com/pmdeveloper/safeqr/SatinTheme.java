package com.pmdeveloper.safeqr;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.*;
import android.view.Gravity;
import android.widget.*;

public final class SatinTheme {
    public final boolean dark;
    public final int surfaceBg, frostedCard, pillBg, rimColor, ink, muted;
    public final int accentStart, accentEnd, accentLip, neutralStart, neutralEnd, neutralLip;
    public final int orb1, orb2, orb3;

    public SatinTheme(boolean dark) {
        this.dark = dark;
        this.accentStart = 0xFF0284C7;
        this.accentEnd = 0xFF0369A1;
        this.accentLip = 0xFF075985;
        this.orb1 = 0x550284C7;
        this.orb2 = 0x4438BDF8;
        this.orb3 = 0x380EA5E9;
        if (dark) {
            surfaceBg = 0xFF0C141A; frostedCard = 0xDC13212B; pillBg = 0xCC1B2E3D;
            rimColor = 0x337DD3FC; ink = 0xFFF7F7FA; muted = 0xFFB0B3C2;
            neutralStart = 0xFF1A2B38; neutralEnd = 0xFF121E28; neutralLip = 0xFF091117;
        } else {
            surfaceBg = 0xFFEFF9FC; frostedCard = 0xE5FFFFFF; pillBg = 0xEDFFFFFF;
            rimColor = 0xFFFFFFFF; ink = 0xFF1A1B22; muted = 0xFF646674;
            neutralStart = 0xFFFFFFFF; neutralEnd = 0xFFE0F2FA; neutralLip = 0xFFBAE0F2;
        }
    }
    public static int dp(Context ctx, float dp) { return Math.round(dp * ctx.getResources().getDisplayMetrics().density); }
    public Drawable cardDrawable(Context ctx, float rDp) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE); d.setCornerRadius(dp(ctx, rDp));
        d.setColor(frostedCard); d.setStroke(dp(ctx, 1f), rimColor);
        return d;
    }
    public Drawable satinSlabDrawable(Context ctx, boolean primary, float rDp) {
        int r = dp(ctx, rDp); int lipPx = dp(ctx, 2f);
        GradientDrawable lip = new GradientDrawable();
        lip.setShape(GradientDrawable.RECTANGLE); lip.setCornerRadius(r); lip.setColor(primary ? accentLip : neutralLip);
        GradientDrawable face = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{primary ? accentStart : neutralStart, primary ? accentEnd : neutralEnd});
        face.setShape(GradientDrawable.RECTANGLE); face.setCornerRadius(r);
        face.setStroke(dp(ctx, 0.75f), primary ? 0x44FFFFFF : (dark ? 0x26FFFFFF : 0xCCFFFFFF));
        LayerDrawable ld = new LayerDrawable(new Drawable[]{lip, face});
        ld.setLayerInset(1, 0, 0, 0, lipPx);
        return ld;
    }
    public Drawable pillDrawable(Context ctx, boolean active) {
        if (active) return satinSlabDrawable(ctx, true, 20f);
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE); d.setCornerRadius(dp(ctx, 20f));
        d.setColor(pillBg); d.setStroke(dp(ctx, 0.75f), rimColor);
        return d;
    }
    public LinearLayout buildSatinButton(Context ctx, int iconRes, String label, boolean primary) {
        LinearLayout btn = new LinearLayout(ctx);
        btn.setOrientation(LinearLayout.HORIZONTAL); btn.setGravity(Gravity.CENTER);
        btn.setBackground(satinSlabDrawable(ctx, primary, 14f));
        int h = dp(ctx, 10f), v = dp(ctx, 9f);
        btn.setPadding(h, v, h, v + dp(ctx, 1.5f)); btn.setMinimumHeight(dp(ctx, 48f));
        btn.setClickable(true); btn.setFocusable(true);
        int fg = primary ? Color.WHITE : ink;
        if (iconRes != 0) {
            ImageView iv = new ImageView(ctx); iv.setImageResource(iconRes); iv.setColorFilter(fg);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(ctx, 17f), dp(ctx, 17f));
            lp.rightMargin = dp(ctx, 6f); btn.addView(iv, lp);
        }
        TextView tv = new TextView(ctx); tv.setText(label); tv.setTextColor(fg); tv.setTextSize(13f); tv.setMaxLines(1);
        tv.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        btn.addView(tv);
        return btn;
    }
}
