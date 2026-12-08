package com.pmdeveloper.safeqr;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

import com.pmdeveloper.safeqr.QrAuditCore.Verdict;

public final class SafeQrViews {

    private SafeQrViews() {}

    public static final class AuroraBackdropView extends View {
        private final SatinTheme theme;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        public AuroraBackdropView(Context ctx, SatinTheme theme) { super(ctx); this.theme = theme; }

        @Override protected void onDraw(Canvas c) {
            int w = getWidth(), h = getHeight();
            c.drawColor(theme.surfaceBg);
            paint.setShader(new RadialGradient(w * 0.16f, h * 0.14f, Math.max(1f, w * 0.72f), theme.orb1, 0, Shader.TileMode.CLAMP));
            c.drawCircle(w * 0.16f, h * 0.14f, w * 0.72f, paint);
            paint.setShader(new RadialGradient(w * 0.85f, h * 0.35f, Math.max(1f, w * 0.65f), theme.orb2, 0, Shader.TileMode.CLAMP));
            c.drawCircle(w * 0.85f, h * 0.35f, w * 0.65f, paint);
            paint.setShader(new RadialGradient(w * 0.45f, h * 0.88f, Math.max(1f, w * 0.72f), theme.orb3, 0, Shader.TileMode.CLAMP));
            c.drawCircle(w * 0.45f, h * 0.88f, w * 0.72f, paint);
            paint.setShader(null);
        }
    }

    public static final class SafetyShieldView extends View {
        private final SatinTheme theme;
        private Verdict verdict = Verdict.SAFE;
        private String title = "SAFE";
        private String subtitle = "";
        private final Paint ringP = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint tP = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint sP = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF oval = new RectF();

        public SafetyShieldView(Context ctx, SatinTheme theme) {
            super(ctx);
            this.theme = theme;
            ringP.setStyle(Paint.Style.STROKE);
            ringP.setStrokeWidth(SatinTheme.dp(ctx, 8f));
            tP.setTextAlign(Paint.Align.CENTER);
            tP.setTextSize(SatinTheme.dp(ctx, 18f));
            tP.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.BOLD));
            sP.setTextAlign(Paint.Align.CENTER);
            sP.setTextSize(SatinTheme.dp(ctx, 11.5f));
            sP.setColor(theme.muted);
        }

        public void update(Verdict v, String t, String sub) {
            this.verdict = v;
            this.title = t != null ? t : "";
            this.subtitle = sub != null ? sub : "";
            invalidate();
        }

        @Override protected void onDraw(Canvas c) {
            int col = verdict == Verdict.DANGER ? 0xFFEF4444 : (verdict == Verdict.CAUTION ? 0xFFF59E0B : 0xFF10B981);
            ringP.setColor(col);
            tP.setColor(col);
            float w = getWidth(), h = getHeight();
            float r = Math.min(w * 0.16f, h * 0.34f);
            float cx = w * 0.5f, cy = h * 0.40f;
            oval.set(cx - r, cy - r, cx + r, cy + r);
            c.drawArc(oval, 0f, 360f, false, ringP);
            c.drawText(title, cx, cy + SatinTheme.dp(getContext(), 6f), tP);
            c.drawText(subtitle, cx, h - SatinTheme.dp(getContext(), 8f), sP);
        }
    }
}
