package com.icar.toolbox;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * 岁岁长安新拟态白色 UI 基础件。
 *
 * 统一色板与形状：浅灰蓝底、双向柔和阴影的抬起卡片、凹槽输入框、
 * 主色渐变按钮。全部用代码搭控件，避免散落的 XML 皮肤。
 */
final class Ui {

    // ---------- 色板（与岁岁长安新拟态白一致） ----------
    static final int BG = 0xFFE6E9EF;
    static final int SURFACE = 0xFFE9ECF1;
    static final int ACCENT = 0xFF2456E6;
    static final int ACCENT_2 = 0xFF5B8BFF;
    static final int TXT1 = 0xFF2B3038;
    static final int TXT2 = 0xFF5C6470;
    static final int TXT3 = 0xFF8A919C;
    static final int ICON = 0xFF3A404B;
    static final int OK = 0xFF1B7A4C;
    static final int WARN = 0xFFA8501A;
    static final int ERR = 0xFFB4322B;
    static final int WHITE = 0xFFFFFFFF;
    static final int DIVIDER = 0xFFDDE1E8;

    private Ui() {
    }

    enum Style {RAISED, INSET, PRIMARY, SELECTED}

    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    static int px(Context c, float v) {
        return dp(c, v);
    }

    // ---------- 文本 ----------
    static TextView text(Context c, CharSequence s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        t.setIncludeFontPadding(false);
        return t;
    }

    static TextView paragraph(Context c, CharSequence s, float sp, int color) {
        TextView t = text(c, s, sp, color, false);
        t.setLineSpacing(dp(c, 3), 1.0f);
        return t;
    }

    static void margins(View v, int leftDp, int topDp, int rightDp, int bottomDp) {
        ViewGroup.LayoutParams raw = v.getLayoutParams();
        if (raw instanceof LinearLayout.LayoutParams) {
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) raw;
            lp.setMargins(dp(v.getContext(), leftDp), dp(v.getContext(), topDp),
                    dp(v.getContext(), rightDp), dp(v.getContext(), bottomDp));
            v.setLayoutParams(lp);
        } else if (raw instanceof FrameLayout.LayoutParams) {
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) raw;
            lp.setMargins(dp(v.getContext(), leftDp), dp(v.getContext(), topDp),
                    dp(v.getContext(), rightDp), dp(v.getContext(), bottomDp));
            v.setLayoutParams(lp);
        }
    }

    static View space(Context c, float hDp) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(c, hDp)));
        return v;
    }

    static View divider(Context c) {
        View v = new View(c);
        v.setBackgroundColor(DIVIDER);
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(c, 1))));
        return v;
    }

    // ---------- 新拟态背景 ----------
    static final class NeuDrawable extends Drawable {
        private final Style style;
        private final float radius;
        private final float margin;
        private final float density;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private boolean pressed;

        NeuDrawable(Context c, Style style, float radiusDp, float marginDp) {
            this.style = style;
            this.density = c.getResources().getDisplayMetrics().density;
            this.radius = radiusDp * density;
            this.margin = marginDp * density;
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            RectF r = new RectF(b.left + margin, b.top + margin, b.right - margin, b.bottom - margin);
            if (r.width() <= 0 || r.height() <= 0) return;
            paint.setAntiAlias(true);
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(null);
            paint.clearShadowLayer();
            switch (style) {
                case RAISED:
                    if (pressed) drawInset(canvas, r);
                    else drawRaised(canvas, r);
                    break;
                case INSET:
                    drawInset(canvas, r);
                    break;
                case PRIMARY:
                    drawPrimary(canvas, r, pressed);
                    break;
                case SELECTED:
                    drawSelected(canvas, r);
                    break;
            }
        }

        private void drawRaised(Canvas canvas, RectF r) {
            float d = density;
            paint.setColor(SURFACE);
            paint.setShadowLayer(8f * d, -3f * d, -3f * d, 0xF2FFFFFF);
            canvas.drawRoundRect(r, radius, radius, paint);
            paint.setColor(SURFACE);
            paint.setShadowLayer(8f * d, 4f * d, 4f * d, 0x94A0ADC2);
            canvas.drawRoundRect(r, radius, radius, paint);
            paint.clearShadowLayer();
            paint.setColor(SURFACE);
            canvas.drawRoundRect(r, radius, radius, paint);
        }

        private void drawInset(Canvas canvas, RectF r) {
            float d = density;
            paint.clearShadowLayer();
            paint.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom,
                    new int[]{0xFFD6DCE7, 0xFFF1F4F9}, null, Shader.TileMode.CLAMP));
            canvas.drawRoundRect(r, radius, radius, paint);
            paint.setShader(null);
        }

        private void drawPrimary(Canvas canvas, RectF r, boolean down) {
            float d = density;
            int c1 = down ? 0xFF1E48C4 : ACCENT;
            int c2 = down ? 0xFF4C77EC : ACCENT_2;
            paint.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom,
                    new int[]{c1, c2}, null, Shader.TileMode.CLAMP));
            if (!down) {
                paint.setShadowLayer(10f * d, 4f * d, 4f * d, 0x552456E6);
            }
            canvas.drawRoundRect(r, radius, radius, paint);
            paint.clearShadowLayer();
            canvas.drawRoundRect(r, radius, radius, paint);
            paint.setShader(null);
        }

        private void drawSelected(Canvas canvas, RectF r) {
            float d = density;
            paint.clearShadowLayer();
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xFFDCE6FC);
            canvas.drawRoundRect(r, radius, radius, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.2f * d);
            paint.setColor(0xFF7C9BEF);
            canvas.drawRoundRect(r, radius, radius, paint);
            paint.setStyle(Paint.Style.FILL);
        }

        @Override
        protected boolean onStateChange(int[] state) {
            boolean down = false;
            for (int s : state) {
                if (s == android.R.attr.state_pressed) {
                    down = true;
                    break;
                }
            }
            if (down != pressed) {
                pressed = down;
                invalidateSelf();
                return true;
            }
            return super.onStateChange(state);
        }

        @Override
        public boolean isStateful() {
            return true;
        }

        @Override
        public void setAlpha(int alpha) {
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    /** 新拟态面板：可抬起 / 可凹陷，内容四周留出阴影安全边距 */
    static class NeuPanel extends LinearLayout {
        final Style style;
        final float marginPx;
        final Context ctx;

        NeuPanel(Context c, Style style, float radiusDp, float marginDp) {
            super(c);
            this.ctx = c;
            this.style = style;
            this.marginPx = dp(c, marginDp);
            setOrientation(VERTICAL);
            setBackground(new NeuDrawable(c, style, radiusDp, marginDp));
            if (style == Style.RAISED || style == Style.PRIMARY || style == Style.SELECTED) {
                setLayerType(View.LAYER_TYPE_SOFTWARE, null);
            }
        }

        void setBoxPadding(float l, float t, float r, float b) {
            int m = Math.round(marginPx);
            setPadding(m + dp(ctx, l), m + dp(ctx, t), m + dp(ctx, r), m + dp(ctx, b));
        }
    }

    /** 新拟态按钮（纯文本） */
    static final class NeuButton extends TextView {
        private final Context ctx;
        private Style style;
        private final float radiusDp;
        private final float marginDp;

        NeuButton(Context c, String label, Style style, float radiusDp, float marginDp,
                  float padHDp, float padVDp, float sizeSp, boolean bold) {
            super(c);
            this.ctx = c;
            this.style = style;
            this.radiusDp = radiusDp;
            this.marginDp = marginDp;
            setText(label);
            setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
            setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            setIncludeFontPadding(false);
            setGravity(Gravity.CENTER);
            setClickable(true);
            setFocusable(true);
            setPadding(dp(c, marginDp + padHDp), dp(c, marginDp + padVDp),
                    dp(c, marginDp + padHDp), dp(c, marginDp + padVDp));
            applyStyle();
        }

        private void applyStyle() {
            setBackground(new NeuDrawable(ctx, style, radiusDp, marginDp));
            setTextColor(style == Style.PRIMARY ? WHITE : style == Style.SELECTED ? ACCENT : TXT1);
            if (style != Style.INSET) setLayerType(View.LAYER_TYPE_SOFTWARE, null);
            else setLayerType(View.LAYER_TYPE_NONE, null);
        }

        void setStyle(Style s) {
            if (s == style) return;
            style = s;
            applyStyle();
            invalidate();
        }

        @Override
        public void setEnabled(boolean enabled) {
            super.setEnabled(enabled);
            setAlpha(enabled ? 1f : 0.45f);
        }
    }

    static NeuButton button(Context c, String label, Style style) {
        return new NeuButton(c, label, style, 14, 11, 12, 11, 15, true);
    }

    static NeuButton smallButton(Context c, String label, Style style) {
        return new NeuButton(c, label, style, 12, 11, 8, 7, 13, true);
    }

    static NeuButton chip(Context c, String label, boolean selected) {
        return chip(c, label, selected, null);
    }

    static NeuButton chip(Context c, String label, boolean selected, View.OnClickListener l) {
        NeuButton b = new NeuButton(c, label, selected ? Style.SELECTED : Style.RAISED,
                999, 11, 10, 7, 11.5f, false);
        b.setTextColor(selected ? ACCENT : TXT2);
        if (l != null) b.setOnClickListener(l);
        else {
            b.setClickable(false);
            b.setFocusable(false);
        }
        return b;
    }

    static NeuPanel raisedCard(Context c) {
        NeuPanel p = new NeuPanel(c, Style.RAISED, 22, 13);
        p.setBoxPadding(16, 14, 16, 14);
        p.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return p;
    }

    static NeuPanel iconButton(Context c, int iconRes, String desc, View.OnClickListener l) {
        NeuPanel p = new NeuPanel(c, Style.RAISED, 999, 11);
        int total = dp(c, 54);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(total, total);
        p.setLayoutParams(lp);
        p.setGravity(Gravity.CENTER);
        ImageView iv = new ImageView(c);
        iv.setImageResource(iconRes);
        iv.setColorFilter(ICON);
        int is = dp(c, 18);
        p.addView(iv, new LinearLayout.LayoutParams(is, is));
        p.setContentDescription(desc);
        p.setClickable(true);
        p.setFocusable(true);
        p.setOnClickListener(l);
        return p;
    }

    static void tintIcon(ImageView iv, int color) {
        iv.setColorFilter(color);
    }

    static ImageView icon(Context c, int res, int sizeDp, int color) {
        ImageView iv = new ImageView(c);
        iv.setImageResource(res);
        iv.setColorFilter(color);
        iv.setLayoutParams(new LinearLayout.LayoutParams(dp(c, sizeDp), dp(c, sizeDp)));
        return iv;
    }

    static TextView noteBox(Context c, String text) {
        TextView t = text(c, text, 12.5f, TXT3, false);
        t.setLineSpacing(dp(c, 2), 1f);
        t.setBackground(new NeuDrawable(c, Style.INSET, 12, 4));
        t.setPadding(dp(c, 16), dp(c, 13), dp(c, 16), dp(c, 13));
        return t;
    }

    static EditText input(Context c, String hint, int inputType) {
        EditText e = new EditText(c);
        e.setBackground(new NeuDrawable(c, Style.INSET, 14, 6));
        e.setPadding(dp(c, 18), dp(c, 14), dp(c, 18), dp(c, 14));
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        e.setTextColor(TXT1);
        e.setHintTextColor(TXT3);
        e.setHint(hint);
        e.setInputType(inputType);
        e.setSingleLine(true);
        e.setHighlightColor(0x332456E6);
        e.setSelectAllOnFocus(false);
        return e;
    }

    static LinearLayout field(Context c, String label, View input) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView l = text(c, label, 12.5f, TXT2, false);
        l.setPadding(dp(c, 6), 0, 0, dp(c, 4));
        box.addView(l);
        box.addView(input, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return box;
    }

    static LinearLayout quickTile(Context c, int iconRes, String label, View.OnClickListener l) {
        NeuPanel tile = new NeuPanel(c, Style.RAISED, 20, 11);
        tile.setBoxPadding(4, 10, 4, 9);
        tile.setGravity(Gravity.CENTER);
        tile.setClickable(true);
        tile.setFocusable(true);
        tile.setOnClickListener(l);
        ImageView iv = icon(c, iconRes, 24, ICON);
        tile.addView(iv, new LinearLayout.LayoutParams(dp(c, 26), dp(c, 26)));
        TextView tv = text(c, label, 12.5f, TXT2, false);
        tv.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = dp(c, 8);
        tile.addView(tv, tlp);
        return boxVertical(tile);
    }

    private static LinearLayout boxVertical(View child) {
        LinearLayout wrap = new LinearLayout(child.getContext());
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        wrap.addView(child, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return wrap;
    }

    static TextView indexBadge(Context c, String number) {
        TextView t = text(c, number, 13, ACCENT, true);
        t.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(0xFFDCE6FC);
        t.setBackground(bg);
        t.setLayoutParams(new LinearLayout.LayoutParams(dp(c, 30), dp(c, 30)));
        return t;
    }

    static View dot(Context c, int color, int sizeDp) {
        View v = new View(c);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(color);
        v.setBackground(g);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(c, sizeDp), dp(c, sizeDp)));
        return v;
    }

    static LinearLayout.LayoutParams lpw(float weight) {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, weight);
    }

    static LinearLayout.LayoutParams lpm() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    // ---------- 进度条 ----------
    static final class NeuProgress extends View {
        private int progress;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        NeuProgress(Context c) {
            super(c);
            setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 16)));
        }

        void setProgress(int value) {
            progress = Math.max(0, Math.min(100, value));
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float h = dp(getContext(), 8);
            float top = (getHeight() - h) / 2f;
            float r = h / 2f;
            RectF track = new RectF(0, top, getWidth(), top + h);
            paint.setShader(null);
            paint.setColor(0xFFD8DDE7);
            canvas.drawRoundRect(track, r, r, paint);
            if (progress > 0) {
                float right = getWidth() * progress / 100f;
                canvas.save();
                canvas.clipRect(0, top, right, top + h);
                paint.setShader(new LinearGradient(0, 0, getWidth(), 0,
                        new int[]{ACCENT, ACCENT_2}, null, Shader.TileMode.CLAMP));
                canvas.drawRoundRect(track, r, r, paint);
                canvas.restore();
                paint.setShader(null);
            }
        }
    }

    // ---------- 底部面板 ----------
    static final class Sheet {
        final Dialog dialog;
        final LinearLayout body;
        private final LinearLayout actions;
        private final Activity activity;

        Sheet(Activity a, String title, String note) {
            this.activity = a;
            dialog = new Dialog(a);
            dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

            LinearLayout wrap = new LinearLayout(a);
            wrap.setOrientation(LinearLayout.VERTICAL);
            wrap.setPadding(dp(a, 4), dp(a, 6), dp(a, 4), dp(a, 8));

            NeuPanel card = new NeuPanel(a, Style.RAISED, 26, 16);
            card.setBoxPadding(16, 14, 16, 12);

            LinearLayout head = new LinearLayout(a);
            head.setOrientation(LinearLayout.HORIZONTAL);
            head.setGravity(Gravity.CENTER_VERTICAL);
            TextView titleView = text(a, title, 19f, TXT1, true);
            head.addView(titleView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView close = text(a, "关闭", 14f, ACCENT, true);
            close.setPadding(dp(a, 10), dp(a, 6), dp(a, 4), dp(a, 6));
            close.setOnClickListener(v -> dismiss());
            head.addView(close);
            card.addView(head);

            if (note != null && !note.isEmpty()) {
                TextView nt = paragraph(a, note, 12.5f, TXT3);
                LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                nlp.topMargin = dp(a, 4);
                card.addView(nt, nlp);
            }

            ScrollView scroll = new MaxHeightScrollView(a);
            scroll.setVerticalScrollBarEnabled(false);
            body = new LinearLayout(a);
            body.setOrientation(LinearLayout.VERTICAL);
            scroll.addView(body, new ScrollView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            card.addView(scroll, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            actions = new LinearLayout(a);
            actions.setOrientation(LinearLayout.VERTICAL);
            card.addView(actions, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            wrap.addView(card, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            dialog.setContentView(wrap);

            Window w = dialog.getWindow();
            if (w != null) {
                w.setBackgroundDrawable(new ColorDrawable(0));
                w.setGravity(Gravity.BOTTOM);
                w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
                w.setDimAmount(0.28f);
                w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            }
            dialog.setOnShowListener(d -> {
                Window win = dialog.getWindow();
                if (win != null) {
                    win.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    win.getDecorView().setPadding(0, 0, 0, 0);
                }
            });
        }

        void addAction(String label, boolean primary, View.OnClickListener l) {
            NeuButton b = new NeuButton(activity, label, primary ? Style.PRIMARY : Style.RAISED,
                    14, 11, 12, 11, 15, true);
            b.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            b.setOnClickListener(l);
            actions.addView(b);
        }

        void addAction(String label, boolean primary, Runnable r) {
            addAction(label, primary, v -> r.run());
        }

        void show() {
            if (!activity.isFinishing() && !activity.isDestroyed()) dialog.show();
        }

        void dismiss() {
            try {
                dialog.dismiss();
            } catch (Throwable ignored) {
            }
        }

        boolean isShowing() {
            return dialog.isShowing();
        }

        void setOnDismissListener(android.content.DialogInterface.OnDismissListener l) {
            dialog.setOnDismissListener(l);
        }
    }

    static final class MaxHeightScrollView extends ScrollView {
        private final float fraction;

        MaxHeightScrollView(Context c) {
            this(c, 0.58f);
        }

        MaxHeightScrollView(Context c, float fraction) {
            super(c);
            this.fraction = fraction;
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int max = (int) (getResources().getDisplayMetrics().heightPixels * fraction);
            int mode = MeasureSpec.getMode(heightMeasureSpec);
            int size = MeasureSpec.getSize(heightMeasureSpec);
            if (mode == MeasureSpec.UNSPECIFIED || size > max) {
                heightMeasureSpec = MeasureSpec.makeMeasureSpec(max, MeasureSpec.AT_MOST);
            }
            super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        }
    }

    static Sheet alert(Activity a, String title, String message, String button, Runnable onOk) {
        Sheet s = new Sheet(a, title, null);
        TextView body = paragraph(a, message, 13.5f, TXT2);
        body.setPadding(dp(a, 6), dp(a, 10), dp(a, 6), dp(a, 6));
        s.body.addView(body);
        s.addAction(button, true, () -> {
            s.dismiss();
            if (onOk != null) onOk.run();
        });
        s.show();
        return s;
    }

    @SuppressWarnings("unused")
    static int color(int argb) {
        return Color.argb(Color.alpha(argb), Color.red(argb), Color.green(argb), Color.blue(argb));
    }
}
