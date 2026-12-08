package com.clearblue.dynamicisland;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Choreographer;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * 灵动岛本体：一颗会呼吸、会变形的小胶囊。
 *
 * 自绘液体边缘 + 每帧 Choreographer 驱动；文字用 BlurText 做「带模糊的淡入淡出」，
 * 淡入自下向中间、淡出自中间向上，位移被夹在背景边框内；背景宽高按内容测量值自适应；
 * 一段时间没有内容就收成小球并向上滑出屏幕，来了内容再从上方滑下来、放大到内容大小。
 */
public class IslandPill extends FrameLayout {

    public interface LayoutApplier {
        void apply(int widthPx, int heightPx, int radiusPx, int offsetYPx);
    }

    public interface Host {
        void onCollapseRequested();

        void onAction(String action);

        void onSwipe(int direction);
    }

    public static class Item {
        public int glyph = GlyphView.BELL;
        public String compact = "";
        public String title = "";
        public String subtitle = "";
        public String leftAction;
        public String leftGlyphAction;
        public String rightAction;
        public String rightGlyphAction;
        /** 第三个动作（计时器的「关闭」）：为空时按钮不出现。 */
        public String altAction;
        public String altGlyphAction;
        public float progress = -1f;
        public int kind = KIND_PLAIN;
        public boolean playing;
        /** 只是「没内容时的兜底」：安静一会儿就会收成球滑走。 */
        /** 来电：显示在卡片上的号码/名称与时间。 */
        public String caller;
        public String callWhen;
        /** 来电方应用/联系人图标，没有就用灰白人物头像。 */
        public android.graphics.drawable.Drawable callIcon;
        public boolean quiet;
        /** 新消息 / 来电 / 切歌：岛要从上方滑下来放大展示一次。 */
        public boolean alert;

        public static final int KIND_PLAIN = 0;
        public static final int KIND_BATTERY = 1;
        public static final int KIND_TIMER = 2;
        public static final int KIND_MUSIC = 3;
        public static final int KIND_CALL = 4;
        public static final int KIND_NOTIF = 5;
    }

    private final Palette p;
    private final Host host;
    private final LayoutApplier applier;

    // ---- 自绘液体 ----
    private final Paint bodyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sheenPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glintPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint progressPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float glowPhase;
    private final Paint sigPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path bodyPath = new Path();
    private final RectF tmpRect = new RectF();
    private final float[] xs = new float[181];
    private final float[] ys = new float[181];

    private float phase = 0f;
    private boolean ticking = false;
    /** 设置页里的静态预览不需要逐帧动画（也避免测试环境里的空转）。 */
    private boolean frameLoop = true;

    public void setFrameLoopEnabled(boolean enabled) {
        frameLoop = enabled;
        if (!enabled) stopTick();
    }
    private long lastFrameNs = 0L;
    private float wobbleAmp = 0f;
    private float wobbleBoost = 0f;
    private float breath = 0f;
    private float sheenX = 0f;
    /** 来电时边缘光晕脉动的强度 0..1。 */
    private float callPulse = 0f;

    // ---- 内容 ----
    private final LinearLayout compactRow;
    private final LinearLayout expandBox;
    private final GlyphView compactGlyph;
    private final BlurText compactText;
    private final GlyphView expandGlyph;
    private ImageView expandIcon;
    private final BlurText titleView;
    private final BlurText subView;
    private final WaveBars waveBars;
    private final PulseRings pulseRings;
    private final FrameLayout progressTrack;
    private final View progressFill;
    private final LinearLayout actionRow;
    private final TextView leftBtn;
    private final TextView rightBtn;
    /** 第三个动作（目前给计时器做「关闭」），没内容时隐藏。 */
    private final TextView altBtn;

    private int pillW;
    private int pillH;
    private int radiusPx;
    private LinearGradient sheenShader;
    private float sheenTop = -1f;
    private android.graphics.BlurMaskFilter glowFilter;
    private int baseOffsetY;
    private int naturalW;
    private int tint = 0xFF16B98C;
    private int bgColor = 0xFF08090A;
    private int bgColor2 = 0xFF12211C;
    private boolean bgGradient = false;
    private float bgAlpha = 1f;

    private boolean expanded;
    private boolean asleep;
    /** 额外竖向位移（像素）：负值把岛推向上方屏幕外。 */
    private float slide;

    private ValueAnimator sizeAnim;
    /** 0=紧凑胶囊，1=展开；用来衔接圆角与内容透明度。 */
    private float morph;
    private ValueAnimator slideAnim;
    private ValueAnimator contentAnim;
    private ValueAnimator compactFade;
    private LinearLayout callBox;
    private AvatarBox callAvatar;
    private TextView callName;
    private TextView callState;
    private TextView callTime;
    private TextView callAnswer;
    private TextView callEnd;
    /** 来电时真正生效的卡片高度（大卡片比普通卡片高）。 */
    private boolean callVisible;
    private float contentP = 0f;

    private Item item = new Item();
    private int lastKind = -1;
    /** 充电时不让岛自动收回去，预计时间要一直看得见。 */
    private boolean keepAwake;

    private final Handler idle = new Handler(Looper.getMainLooper());
    /** 新消息展示一段时间后自动收回成胶囊（不是直接睡走）。 */
    /** 用户 6 秒没再点，收成胶囊。 */
    private final Runnable autoCollapse = new Runnable() {
        @Override
        public void run() {
            if (asleep || !expanded) return;
            if (keepAwake) { idle.postDelayed(this, TAP_IDLE_MS); return; }
            // 播放音乐/有任务时不应该自动收：只有真正空闲（只剩电量）才收
            if (item != null && item.kind == Item.KIND_MUSIC) return;
            setExpanded(false, true);
            // 正在放歌的时候，收起后直接滑出屏幕，别留一个小块挡视野
            if (item != null && item.kind == Item.KIND_MUSIC) {
                idle.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        if (!asleep && !expanded) sleepAway();
                    }
                }, 900);
            } else {
                idle.postDelayed(retractRunnable, TAP_IDLE_MS);
            }
        }
    };

    /** 再 6 秒没动静：文字淡出、收成球、向上滑出（像一滴水往上走）。 */
    private final Runnable retractRunnable = new Runnable() {
        @Override
        public void run() {
            // 使用者要的是“收回后停在默认状态（显示电量的那条小胶囊）”，
            // 不是收成球飞出屏幕，所以这里只保证它是收起态。
            if (!asleep && expanded) setExpanded(false, true);
        }
    };

    public static final long TAP_IDLE_MS = 6000L;

    /** 每次点击都把两个计时清掉重来。 */
    private void resetTapTimer() {
        idle.removeCallbacks(autoCollapse);
        idle.removeCallbacks(retractRunnable);
        idle.removeCallbacks(sleepRunnable);
        idle.postDelayed(autoCollapse, TAP_IDLE_MS);
    }
    private final Runnable sleepRunnable = new Runnable() {
        @Override
        public void run() {
            if (!asleep && item.quiet && !expanded) sleepAway();
        }
    };

    private float downX;
    private float downY;
    private long downAt;
    private boolean draggingSize;
    private float dragProgress;

    public IslandPill(Context c, Palette p, Host host, LayoutApplier applier) {
        super(c);
        this.p = p;
        this.host = host;
        this.applier = applier;
        setWillNotDraw(false);

        compactRow = new LinearLayout(c);
        compactRow.setOrientation(LinearLayout.HORIZONTAL);
        compactRow.setGravity(Gravity.CENTER);
        compactGlyph = new GlyphView(c);
        compactGlyph.setTint(0xFF9FE9CF);
        compactRow.addView(compactGlyph, new LinearLayout.LayoutParams(dp(15), dp(15)));
        compactText = new BlurText(c);
        compactText.setTextSize(12.5f);
        compactText.setBold(true);
        compactText.setTextColor(0xFFEAFBF5);
        LinearLayout.LayoutParams ctLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ctLp.leftMargin = dp(6);
        compactRow.addView(compactText, ctLp);
        addView(compactRow, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        expandBox = new LinearLayout(c);
        expandBox.setOrientation(LinearLayout.VERTICAL);
        expandBox.setPadding(dp(20), dp(11), dp(20), dp(11));
        expandBox.setAlpha(0f);

        LinearLayout head = new LinearLayout(c);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        expandGlyph = new GlyphView(c);
        expandGlyph.setTint(0xFF9FE9CF);
        FrameLayout iconBox = new FrameLayout(c);
        iconBox.addView(expandGlyph, new FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER));
        expandIcon = new ImageView(c);
        expandIcon.setScaleType(ImageView.ScaleType.CENTER_CROP);
        expandIcon.setVisibility(GONE);
        iconBox.addView(expandIcon, new FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER));
        head.addView(iconBox, new LinearLayout.LayoutParams(dp(18), dp(18)));
        LinearLayout texts = new LinearLayout(c);
        texts.setOrientation(LinearLayout.VERTICAL);
        Ui.pad(texts, c, 8, 0, 0, 0);
        titleView = new BlurText(c);
        titleView.setTextSize(13.5f);
        titleView.setBold(true);
        titleView.setTextColor(0xFFF2FBF8);
        subView = new BlurText(c);
        subView.setTextSize(11.5f);
        subView.setTextColor(0xFFB9D8CD);
        texts.addView(titleView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        texts.addView(subView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        head.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        expandBox.addView(head, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        waveBars = new WaveBars(c);
        LinearLayout.LayoutParams waveLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(18));
        waveLp.topMargin = dp(4);
        expandBox.addView(waveBars, waveLp);

        pulseRings = new PulseRings(c);
        LinearLayout.LayoutParams ringLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(12));
        ringLp.topMargin = dp(4);
        expandBox.addView(pulseRings, ringLp);

        progressTrack = new FrameLayout(c);
        GradientDrawable trackBg = new GradientDrawable();
        trackBg.setColor(0x26FFFFFF);
        trackBg.setCornerRadius(dp(3));
        progressTrack.setBackground(trackBg);
        progressFill = new View(c);
        GradientDrawable fillBg = new GradientDrawable();
        fillBg.setColor(0x99EAFBF5);
        fillBg.setCornerRadius(dp(3));
        progressFill.setBackground(fillBg);
        progressTrack.addView(progressFill, new FrameLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT));
        LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(4));
        barLp.topMargin = dp(8);
        progressTrack.addOnLayoutChangeListener(new OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int l, int t, int r, int b,
                                       int ol, int ot, int or, int ob) {
                // 轨道每次被重新量出宽度，都按当前百分比重新摆填充条
                applyProgressNow();
            }
        });
        expandBox.addView(progressTrack, barLp);

        actionRow = new LinearLayout(c);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);
        actionRow.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams actLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        actLp.topMargin = dp(6);
        expandBox.addView(actionRow, actLp);

        leftBtn = actionChip(c);
        rightBtn = actionChip(c);
        altBtn = actionChip(c);
        LinearLayout.LayoutParams chipLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        chipLp.leftMargin = dp(8);
        actionRow.addView(leftBtn, chipLp);
        actionRow.addView(rightBtn, chipLp);
        actionRow.addView(altBtn, chipLp);

        addView(expandBox, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        expandBox.setVisibility(INVISIBLE);

        callBox = new LinearLayout(c);
        callBox.setOrientation(LinearLayout.VERTICAL);
        callBox.setPadding(dp(16), dp(12), dp(16), dp(12));
        callBox.setAlpha(0f);

        LinearLayout callHead = new LinearLayout(c);
        callHead.setOrientation(LinearLayout.HORIZONTAL);
        callHead.setGravity(Gravity.CENTER_VERTICAL);

        callAvatar = new AvatarBox(c);
        callHead.addView(callAvatar, new LinearLayout.LayoutParams(dp(46), dp(46)));

        LinearLayout names = new LinearLayout(c);
        names.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams namesLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        namesLp.leftMargin = dp(12);
        callName = Ui.tv(c, "", 16, 0xFFF4FBF8, true);
        callState = Ui.tv(c, "", 11.5f, 0xB3EAFBF5);
        names.addView(callName);
        names.addView(callState);
        callHead.addView(names, namesLp);

        callTime = Ui.tv(c, "", 12, 0xB3EAFBF5);
        callHead.addView(callTime);
        callBox.addView(callHead);

        LinearLayout callActions = new LinearLayout(c);
        callActions.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams caLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        caLp.topMargin = dp(12);
        callBox.addView(callActions, caLp);

        callAnswer = callChip(c, c.getString(R.string.call_answer), 0xFFEAFBF5, 0xFF0E2C24);
        callEnd = callChip(c, c.getString(R.string.call_hangup), 0xFFE5484D, 0xFFFFFFFF);
        LinearLayout.LayoutParams a1 = new LinearLayout.LayoutParams(0, dp(40), 1f);
        LinearLayout.LayoutParams a2 = new LinearLayout.LayoutParams(0, dp(40), 1f);
        a2.leftMargin = dp(10);
        callActions.addView(callAnswer, a1);
        callActions.addView(callEnd, a2);
        callAnswer.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                host.onAction("call_answer");
            }
        });
        callEnd.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                host.onAction("call_end");
            }
        });

        addView(callBox, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        callBox.setVisibility(INVISIBLE);
        titleView.snapHidden();
        subView.snapHidden();
        compactText.snapVisible();
    }

    /** 来电头像：灰白人物头像打底，右下角常驻一个小电话徽标（保证“一定有图标”）。 */
    private class AvatarBox extends FrameLayout {
        private final PersonAvatar person;
        private final ImageView icon;

        AvatarBox(Context c) {
            super(c);
            person = new PersonAvatar(c);
            addView(person, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
            FrameLayout badge = new FrameLayout(c);
            GradientDrawable bd = new GradientDrawable();
            bd.setShape(GradientDrawable.OVAL);
            bd.setColor(0xFF16B98C);
            badge.setBackground(bd);
            GlyphView g = new GlyphView(c);
            g.setGlyph(GlyphView.PHONE);
            g.setTint(0xFFFFFFFF);
            badge.addView(g, new FrameLayout.LayoutParams(dp(10), dp(10), Gravity.CENTER));
            LayoutParams blp = new LayoutParams(dp(18), dp(18), Gravity.END | Gravity.BOTTOM);
            blp.rightMargin = -dp(2);
            blp.bottomMargin = -dp(2);
            addView(badge, blp);
            icon = new ImageView(c);
            icon.setScaleType(ImageView.ScaleType.CENTER_CROP);
            icon.setVisibility(GONE);
            addView(icon, new LayoutParams(dp(46), dp(46)));
        }

        void setAppIcon(android.graphics.drawable.Drawable d) {
            if (d == null) {
                icon.setVisibility(GONE);
                person.setVisibility(VISIBLE);
                return;
            }
            icon.setImageDrawable(d);
            icon.setVisibility(VISIBLE);
            person.setVisibility(GONE);
        }
    }

    private void drawProgress(Canvas canvas) {
        if (item == null || item.progress < 0f) return;
        if (progressTrack.getVisibility() != VISIBLE) return;
        int tw = progressTrack.getWidth() - dp(2);
        if (tw <= 0) return;
        float p = Math.max(0f, Math.min(1f, item.progress));
        float left = progressTrack.getLeft() + dp(1);
        float top = progressTrack.getTop();
        float bottom = progressTrack.getBottom();
        RectF rf = new RectF(left, top, left + tw * p, bottom);
        canvas.drawRoundRect(rf, dp(3), dp(3), progressPaint);
        // 充电：几道光带一起从左往右走，走到右端就绕回左边接着走，不停顿也不瞬移。
        // 已充部分用反转的深色带，未充部分用浅色带，两边都看得出在动。
        if (item.kind == Item.KIND_BATTERY && p < 1f) {
            // 速度按时间算：整条从左到右正好 2 秒，不随帧率飘
            long nowMs = android.os.SystemClock.elapsedRealtime();
            glowPhase = (nowMs % 2000L) / 2000f;
            final float bandW = tw * 0.26f;
            final float stride = tw + bandW;
            final int bands = 3;
            final float fillX = left + tw * p;
            for (int k = 0; k < bands; k++) {
                float sx = left - bandW + (((glowPhase + k / (float) bands) % 1f) * stride);
                float ex = sx + bandW;
                RectF band = new RectF(Math.max(left, sx), top,
                        Math.min(left + tw, ex), bottom);
                if (band.right <= band.left) continue;
                // 未充到的一段：亮青色光带
                canvas.save();
                canvas.clipRect(fillX, top, left + tw, bottom);
                glowPaint.setShader(new android.graphics.LinearGradient(
                        sx, top, ex, bottom,
                        new int[]{0x00FFFFFF, 0x99EAFBF5, 0x00FFFFFF},
                        new float[]{0f, 0.5f, 1f}, android.graphics.Shader.TileMode.CLAMP));
                canvas.drawRoundRect(band, dp(3), dp(3), glowPaint);
                canvas.restore();
                // 已充到的一段：同一道光的反转深色，压在实心上才看得见
                canvas.save();
                canvas.clipRect(left, top, fillX, bottom);
                glowPaint.setShader(new android.graphics.LinearGradient(
                        sx, top, ex, bottom,
                        new int[]{0x00001A18, 0x88003A33, 0x00001A18},
                        new float[]{0f, 0.5f, 1f}, android.graphics.Shader.TileMode.CLAMP));
                canvas.drawRoundRect(band, dp(3), dp(3), glowPaint);
                canvas.restore();
            }
            glowPaint.setShader(null);
            if (isAttachedToWindow()) postInvalidateOnAnimation();
        }
    }

    private void applyProgressNow() {
        float p = item == null ? -1f : item.progress;
        int trackW = progressTrack.getWidth() - dp(2);
        if (trackW <= 0) return;
        int fillW = (int) (trackW * Math.max(0f, Math.min(1f, p)));
        ViewGroup.LayoutParams lp = progressFill.getLayoutParams();
        lp.width = p > 0f ? Math.max(1, fillW) : 0;
        lp.height = ViewGroup.LayoutParams.MATCH_PARENT;
        progressFill.setLayoutParams(lp);
    }

    /** 把 item.progress 画到进度条上；轨道还没量出宽度时下一帧再补。 */
    private void applyProgress() {
        final float p = item == null ? -1f : item.progress;
        progressTrack.post(new Runnable() {
            @Override
            public void run() {
                int trackW = progressTrack.getWidth() - dp(2);
                if (trackW <= 0) {
                    progressTrack.postDelayed(this, 80);
                    return;
                }
                int fillW = (int) (trackW * Math.max(0f, Math.min(1f, p)));
                ViewGroup.LayoutParams lp = progressFill.getLayoutParams();
                lp.width = Math.max(p > 0f ? 1 : 0, fillW);
                lp.height = ViewGroup.LayoutParams.MATCH_PARENT;
                progressFill.setLayoutParams(lp);
            }
        });
    }

    private TextView callChip(Context c, String label, int bg, int fg) {
        TextView t = new TrTextView(c);
        t.setText(label);
        t.setTextSize(13.5f);
        t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        t.setGravity(Gravity.CENTER);
        t.setTextColor(fg);
        GradientDrawable d = new GradientDrawable();
        d.setColor(bg);
        d.setCornerRadius(dp(20));
        t.setBackground(d);
        return t;
    }

    private TextView actionChip(Context c) {
        TextView t = Ui.tv(c, "", 12, 0xFFFFFFFF, true);
        t.setGravity(Gravity.CENTER);
        t.setMinWidth(dp(66));
        Ui.pad(t, c, 13, 5, 13, 5);
        fill(t, 0x1FFFFFFF, dp(99));
        t.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (v == leftBtn) {
                    if (item.leftGlyphAction != null) host.onAction(item.leftGlyphAction);
                } else if (v == rightBtn) {
                    if (item.rightGlyphAction != null) host.onAction(item.rightGlyphAction);
                } else if (v == altBtn) {
                    if (item.altGlyphAction != null) host.onAction(item.altGlyphAction);
                }
            }
        });
        return t;
    }

    private void fill(View v, int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(radius);
        v.setBackground(d);
    }

    // ---------- 尺寸与外观 ----------

    public void configure(int pillWidthDp, int pillHeightDp, int radiusDp, int color,
                          int offsetDp) {
        configure(pillWidthDp, pillHeightDp, radiusDp, color, offsetDp, false);
    }

    /**
     * keepState=true 时只换外观，不重排、不停动画、不改滑出位置。
     * 设置页改颜色/透明度用这一条，岛不会“往上窜一下再掉下来”。
     */
    public void configure(int pillWidthDp, int pillHeightDp, int radiusDp, int color,
                          int offsetDp, boolean keepState) {
        this.tint = color;
        bgColor = mix(color, 0xFF08090A, 0.55f);
        bgColor2 = mix(color, 0xFF000000, 0.35f);
        String c2 = Prefs.customColor2(getContext());
        if (c2.length() > 0) {
            try {
                bgColor2 = android.graphics.Color.parseColor(c2.startsWith("#") ? c2 : "#" + c2);
            } catch (Throwable ignored) {
            }
        }
        bgGradient = Prefs.gradient(getContext());
        bgAlpha = Prefs.bgAlpha(getContext()) / 100f;
        pillW = dp(pillWidthDp);
        pillH = dp(Math.max(22, pillHeightDp));
        radiusPx = radiusDp <= 0 ? 0 : Math.min(dp(radiusDp), pillH / 2);
        baseOffsetY = dp(Math.max(0, offsetDp));
        compactGlyph.setTint(mix(color, 0xFFFFFFFF, 0.55f));
        expandGlyph.setTint(mix(color, 0xFFFFFFFF, 0.55f));
        waveBars.setTint(mix(color, 0xFFFFFFFF, 0.45f));
        pulseRings.setTint(mix(color, 0xFFFFFFFF, 0.3f));
        leftBtn.setTextColor(0xFF0E2C24);
        invalidate();
        if (keepState) {
            if (asleep) {
                // 睡眠时岛本来就在屏幕外，按新的上下位置把滑出量重算一遍，
                // 免得被唤醒时从旧位置飞进来
                slide = -(ballSize() + baseOffsetY + dp(24));
            } else if (!expanded) {
                slide = 0f;
            }
            int tw = asleep ? ballSize() : (expanded ? contentWidth() : compactWidth());
            int th = asleep ? ballSize() : (expanded ? contentHeight() : pillH);
            applyLayout(tw, th);
            applyProgress();
            invalidate();
            return;
        }
        // 改设置时把界面拉到确定的稳定态：先停掉在跑的形变，再按当前状态重排
        cancelSize();
        cancelSlide();
        if (asleep) {
            slide = -(ballSize() + baseOffsetY + dp(24));
            morph = 1f;
            compactRow.setVisibility(INVISIBLE);
            applyLayout(ballSize(), ballSize());
        } else if (expanded) {
            morph = 1f;
            contentP = 1f;
            compactRow.setVisibility(GONE);
            expandBox.setVisibility(VISIBLE);
            expandBox.setAlpha(1f);
            titleView.snapVisible();
            subView.snapVisible();
            applyLayout(contentWidth(), contentHeight());
            applyProgress();
        } else {
            morph = 0f;
            contentP = 1f;
            slide = 0f;
            compactRow.setVisibility(VISIBLE);
            expandBox.setVisibility(INVISIBLE);
            compactText.snapVisible();
            applyLayout(compactWidth(), pillH);
        }
        post(new Runnable() {
            @Override
            public void run() {
                requestLayout();
                invalidate();
            }
        });
    }

    /** 收尾校正：把「哪一层该显示」拉回确定状态，杜绝只剩黑底的概率性黑屏。 */
    /** 展开层到底是“来电大卡片”还是普通卡片；两者永远只显示一个。 */
    private void showExpandedLayers(boolean show, float alpha) {
        if (show) {
            if (callVisible) {
                callBox.setVisibility(VISIBLE);
                callBox.setAlpha(alpha);
                expandBox.setVisibility(INVISIBLE);
                expandBox.setAlpha(0f);
            } else {
                expandBox.setVisibility(VISIBLE);
                expandBox.setAlpha(alpha);
                callBox.setVisibility(INVISIBLE);
                callBox.setAlpha(0f);
            }
        } else {
            expandBox.setVisibility(INVISIBLE);
            callBox.setVisibility(INVISIBLE);
        }
    }

    private void normalizeLayers() {
        if (!isAttachedToWindow() && getParent() == null) return;
        if (asleep) {
            compactRow.setVisibility(INVISIBLE);
            expandBox.setVisibility(INVISIBLE);
            return;
        }
        if (expanded) {
            compactRow.setVisibility(GONE);
            if (contentAnim == null) {
                showExpandedLayers(true, 1f);
                titleView.snapVisible();
                subView.snapVisible();
                contentP = 1f;
            } else if (callVisible) {
                callBox.setVisibility(VISIBLE);
                expandBox.setVisibility(INVISIBLE);
            } else {
                expandBox.setVisibility(VISIBLE);
                callBox.setVisibility(INVISIBLE);
            }
        } else {
            showExpandedLayers(false, 0f);
            compactRow.setVisibility(VISIBLE);
            if (compactFade == null && sizeAnim == null) {
                compactText.snapVisible();
                contentP = 0f;
            }
        }
        invalidate();
    }

    private void cancelSize() {
        if (sizeAnim != null) {
            sizeAnim.removeAllListeners();
            sizeAnim.cancel();
            sizeAnim = null;
        }
    }

    private void cancelSlide() {
        if (slideAnim != null) {
            slideAnim.removeAllListeners();
            slideAnim.cancel();
            slideAnim = null;
        }
    }

    /** 紧凑胶囊的实际宽度：用户设的宽度是下限，内容更宽时自己撑开，保证字不被半圆切到。 */
    private int compactWidth() {
        compactText.measure(View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int textW = compactText.getMeasuredWidth();
        int need = dp(15) + dp(6) + textW + dp(14) * 2 + pillH;
        return Math.max(pillW, Math.min(screenW() - dp(16), need));
    }

    private int ballSize() {
        return Math.max(dp(18), pillH);
    }

    private int screenW() {
        return getResources().getDisplayMetrics().widthPixels;
    }

    /** 内容自然宽度（含内边距），限制在屏幕内。 */
    private int contentWidth() {
        measureContent();
        int w = Math.max(pillW, naturalW);
        return Math.min(dp(320), Math.max(dp(96), Math.min(w, screenW() - dp(24))));
    }

    /** 内容自然高度（含内边距）。 */
    private int contentHeight() {
        measureContent();
        int extra = Math.max(0, pillH - dp(30));
        View active = callVisible ? callBox : expandBox;
        int h = Math.max(pillH, active.getMeasuredHeight() + dp(6)) + extra;
        return Math.max(dp(48), h);
    }

    /** 按内容算理想宽度：标题/副标题、以及并排的两个按钮各占多宽，取更宽的那个。 */
    private void measureContent() {
        int padX = dp(28);
        titleView.measure(View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        subView.measure(View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int headW = dp(18) + dp(8)
                + Math.max(titleView.getMeasuredWidth(), subView.getMeasuredWidth());

        int actW = 0;
        int count = 0;
        float chipMax = 0f;
        Paint meter = new Paint(Paint.ANTI_ALIAS_FLAG);
        meter.setTextSize(12f * getResources().getDisplayMetrics().scaledDensity);
        meter.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        for (int i = 0; i < actionRow.getChildCount(); i++) {
            View child = actionRow.getChildAt(i);
            if (!(child instanceof TextView) || child.getVisibility() != VISIBLE) continue;
            CharSequence label = ((TextView) child).getText();
            float textW = meter.measureText(label == null ? "" : label.toString());
            chipMax = Math.max(chipMax, textW + dp(26));
            count++;
        }
        if (count > 0) actW = (int) chipMax * count + dp(8) * (count - 1);

        int maxW = Math.min(dp(320), screenW() - dp(24));
        int inner = Math.max(headW, actW);
        int need = inner + dp(42);
        need = Math.max(need, dp(96));
        if (count > 1) need = Math.max(need, dp(228));
        if (count > 0) need = Math.max(need, dp(214));
        // 胶囊左右各是一个半圆，文字只能落在中间直边里，所以至少留出一个高度
        need = Math.max(need, inner + pillH + dp(18));
        naturalW = Math.max(pillW, Math.min(maxW, need));

        if (callVisible) {
            naturalW = Math.max(naturalW, Math.min(dp(340), screenW() - dp(20)));
        }
        setChipWidths(0);
        expandBox.measure(View.MeasureSpec.makeMeasureSpec(naturalW, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        callBox.measure(View.MeasureSpec.makeMeasureSpec(naturalW, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
    }

    private void setChipWidths(int width) {
        for (int i = 0; i < actionRow.getChildCount(); i++) {
            View child = actionRow.getChildAt(i);
            if (!(child instanceof TextView)) continue;
            ViewGroup.LayoutParams lp = child.getLayoutParams();
            if (lp == null) continue;
            int want = width <= 0 ? ViewGroup.LayoutParams.WRAP_CONTENT : width;
            if (lp.width == want) continue;
            lp.width = want;
            lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            child.setLayoutParams(lp);
        }
    }

    private void applyLayout(int w, int h) {
        int y = baseOffsetY + (int) slide;
        applier.apply(Math.max(1, w), Math.max(1, h), radiusPx, y);
    }

    // ---------- 自绘液体 ----------

    @Override
    protected void dispatchDraw(Canvas canvas) {
        // 内容只许画在岛的形状里面：不然文字会跑到圆角外面，看起来像压在壁纸上
        canvas.save();
        if (!bodyPath.isEmpty()) canvas.clipPath(bodyPath);
        super.dispatchDraw(canvas);
        // 进度填充直接画，不依赖子 View 的二次布局（否则常停在 0%）
        progressPaint.setColor(0xCCEAFBF5);
        drawProgress(canvas);
        canvas.restore();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;

        // 真实灵动岛 = 胶囊：圆角始终等于高度一半；展开时略微收一点，仍保持圆润
        boolean ball = Math.abs(w - h) <= h * 0.2f;
        float autoRadius = h / 2f * (1f - 0.16f * Math.max(0f, Math.min(1f, morph)));
        float radius = radiusPx > 0 ? Math.min(radiusPx, h / 2f) : autoRadius;
        if (ball) radius = Math.min(w, h) / 2f;
        float inset = 1f + wobbleAmp * 0.15f;
        tmpRect.set(inset, inset, w - inset, h - inset);
        float rr = Math.max(2f, Math.min(radius, Math.min(w, h) / 2f - inset));

        // 水感：极轻微的整体呼吸（外扩不超过 1px），不再是方角超椭圆
        // 呼吸只能是 ±1px 的往复，不能累积（累积会把形状撑到画布外，被裁成方角）
        float swell = 1f + 0.012f * (float) Math.sin(breath);
        bodyPath.reset();
        float sw = Math.min((w - inset * 2f) * swell * 0.5f, w / 2f - 0.5f);
        float sh = Math.min((h - inset * 2f) * swell * 0.5f, h / 2f - 0.5f);
        float cx = w / 2f;
        float cy = h / 2f;
        tmpRect.set(cx - sw, cy - sh, cx + sw, cy + sh);
        bodyPath.addRoundRect(tmpRect, Math.min(rr, sh), Math.min(rr, sh), Path.Direction.CW);

        bodyPaint.setStyle(Paint.Style.FILL);
        if (bgGradient) {
            int a1 = (int) (255 * bgAlpha);
            int a2 = (int) (255 * bgAlpha);
            bodyPaint.setShader(new LinearGradient(0f, 0f, w, h,
                    (bgColor & 0x00FFFFFF) | (a1 << 24),
                    (bgColor2 & 0x00FFFFFF) | (a2 << 24), Shader.TileMode.CLAMP));
        } else {
            bodyPaint.setShader(null);
            bodyPaint.setColor((bgColor & 0x00FFFFFF)
                    | ((int) (255 * bgAlpha) << 24));
        }
        canvas.drawPath(bodyPath, bodyPaint);
        bodyPaint.setShader(null);

        // 来电光晕：边缘外扩一圈呼吸的色环
        if (callPulse > 0.02f) {
            glowPaint.setStyle(Paint.Style.STROKE);
            glowPaint.setStrokeWidth(dp(2.2f));
            int a = (int) (callPulse * 150);
            glowPaint.setColor((mix(tint, 0xFFFFFFFF, 0.15f) & 0x00FFFFFF) | (a << 24));
            if (glowFilter == null) {
                glowFilter = new android.graphics.BlurMaskFilter(dp(4),
                        android.graphics.BlurMaskFilter.Blur.NORMAL);
            }
            glowPaint.setMaskFilter(glowFilter);
            canvas.drawPath(bodyPath, glowPaint);
            glowPaint.setMaskFilter(null);
        }

        rimPaint.setStyle(Paint.Style.STROKE);
        rimPaint.setStrokeWidth(dp(0.8f));
        rimPaint.setColor(0x1FFFFFFF);
        canvas.drawPath(bodyPath, rimPaint);

        // 极淡的顶部高光（垂直渐隐），裁进形状里，不留硬接缝
        canvas.save();
        canvas.clipPath(bodyPath);
        float shTop = Math.min(h, dp(34));
        if (sheenShader == null || Math.abs(shTop - sheenTop) > 0.5f) {
            sheenShader = new LinearGradient(0f, 0f, 0f, shTop,
                    new int[]{0x1AFFFFFF, 0x06FFFFFF, 0x00FFFFFF},
                    new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP);
            sheenTop = shTop;
        }
        sheenPaint.setShader(sheenShader);
        canvas.drawRect(0f, 0f, w, h, sheenPaint);
        sheenPaint.setShader(null);
        drawSignature(canvas);
        canvas.restore();
    }

    /** 欠阻尼弹簧：收尾干净、有一点点回弹，像真岛的形变。 */
    private static class Spring implements android.view.animation.Interpolator {
        static final Spring DAMPED = new Spring(0.62f, 3.6f);
        static final Spring SOFT = new Spring(0.9f, 3.0f);
        private final float damp;
        private final float freq;

        Spring(float damp, float freq) {
            this.damp = damp;
            this.freq = freq;
        }

        @Override
        public float getInterpolation(float t) {
            if (t >= 1f) return 1f;
            double v = 1 - Math.exp(-damp * freq * t)
                    * Math.cos(freq * t * (float) Math.PI * 0.5f);
            return (float) Math.max(0, Math.min(1.12, v));
        }
    }

    private static float sign(float v) {
        return v < 0 ? -1f : 1f;
    }

    private int mix(int a, int b, float f) {
        int ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        return 0xFF000000
                | (int) (ar + (br - ar) * f) << 16
                | (int) (ag + (bg - ag) * f) << 8
                | (int) (ab + (bb - ab) * f);
    }

    // ---------- 每帧驱动 ----------

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (frameLoop) startTick();
        if (item.quiet && !expanded) scheduleSleep();
    }

    @Override
    protected void onDetachedFromWindow() {
        stopTick();
        idle.removeCallbacksAndMessages(null);
        super.onDetachedFromWindow();
    }

    private void startTick() {
        if (ticking || !frameLoop) return;
        ticking = true;
        lastFrameNs = 0L;
        Choreographer.getInstance().postFrameCallback(frame);
    }

    private void stopTick() {
        ticking = false;
        Choreographer.getInstance().removeFrameCallback(frame);
    }

    private final Choreographer.FrameCallback frame = new Choreographer.FrameCallback() {
        @Override
        public void doFrame(long frameTimeNanos) {
            if (!ticking) return;
            if (lastFrameNs == 0L) lastFrameNs = frameTimeNanos;
            float dt = Math.min(0.05f, (frameTimeNanos - lastFrameNs) / 1e9f);
            lastFrameNs = frameTimeNanos;

            float speed = Prefs.speed(getContext());
            phase += dt * 2.4f * speed;
            breath += dt * 1.35f * speed;
            float tau = (float) (Math.PI * 2);
            if (phase > tau) phase -= tau;
            if (breath > tau) breath -= tau;
            sheenX += dt * 240f * speed;
            if (sheenX > getWidth()) sheenX = -getWidth() * 0.5f;
            wobbleAmp = dp(expanded ? 1.1f : 0.65f);
            wobbleBoost = Math.max(0f, wobbleBoost - dt * dp(10));

            if (item.kind == Item.KIND_CALL) {
                callPulse = 0.5f + 0.5f * (float) Math.sin(phase * 4.2f);
            } else {
                callPulse = Math.max(0f, callPulse - dt * 2.5f);
            }

            waveBars.step(dt, speed, item.playing);
            pulseRings.step(dt, speed);
            if (item.progress >= 0f && progressFill.getWidth() > 0) {
                progressFill.setAlpha((int) (200 + 55 * Math.sin(phase * 3f)));
            }
            invalidate();
            Choreographer.getInstance().postFrameCallback(this);
        }
    };

    private void drawSignature(Canvas canvas) {
        if (signature.length() == 0 || contentP < 0.25f || !expanded) return;
        // 只在“充电 / 日常电量”两种状态画签名；放歌一律不画，通知、来电、计时也不画
        if (FloatingSheet.mPlaying) return;
        if (item == null) return;
        if (item.kind != Item.KIND_BATTERY && item.kind != Item.KIND_PLAIN) return;
        try {
            sigPaint.setAlpha((int) (140 * contentP));
            sigPaint.setTextSize(dp(9.5f));
            sigPaint.setColor(0xFFCFEDE4);
            float tw = sigPaint.measureText(signature);
            // 圆角越大，文字越要往里缩，否则会被胶囊两端切掉
            float rr = Math.min(radiusPx > 0 ? radiusPx : getHeight() / 2f, getHeight() / 2f);
            float inset = rr * 0.62f + dp(4);
            float x = getWidth() - tw - inset;
            float y = getHeight() - Math.max(dp(7), inset * 0.55f);
            if (x < inset || tw > getWidth() - inset * 2) return;
            canvas.save();
            canvas.drawText(signature, x, y, sigPaint);
            canvas.restore();
        } catch (Throwable ignored) {
        }
    }

    /** 字体描边：给标题、副标题和收起态文字加一圈淡阴影。 */
    public void setTextStroke(boolean on) {
        float r = on ? dp(2.2f) : 0f;
        int col = on ? 0xB3000000 : 0;
        titleView.setStroke(on);
        subView.setStroke(on);
        compactText.setStroke(on);
        invalidate();
    }

    public void setSignature(String s) {
        signature = s == null ? "" : s;
        invalidate();
    }

    /** 设置里开了音效才响，短促一声，不打扰。 */
    private void beep(boolean expand) {
        if (!Prefs.sound(getContext())) return;
        try {
            if (tone == null) {
                tone = new android.media.ToneGenerator(android.media.AudioManager.STREAM_SYSTEM, 40);
            }
            tone.startTone(expand ? android.media.ToneGenerator.TONE_PROP_BEEP2
                    : android.media.ToneGenerator.TONE_PROP_BEEP, 80);
        } catch (Throwable ignored) {
        }
    }

    // ---------- 展开 / 收起 / 睡眠 / 唤醒 ----------

    public boolean isExpanded() {
        return expanded;
    }

    public boolean isAsleep() {
        return asleep;
    }

    public void setExpanded(boolean wantExpand, final boolean animate) {
        if (wantExpand && asleep) wake();
        boolean same = expanded == wantExpand;
        expanded = wantExpand;
        idle.removeCallbacks(sleepRunnable);
        if (same && animate) {
            if (wantExpand) animateToContent();
            return;
        }
        if (!animate) {
            cancelAnims();
            showExpandedLayers(wantExpand, wantExpand ? 1f : 0f);
            compactRow.setVisibility(wantExpand ? GONE : VISIBLE);
            compactText.snapVisible();
            titleView.snapVisible();
            subView.snapVisible();
            contentP = wantExpand ? 1f : 0f;
            applyLayout(wantExpand ? contentWidth() : compactWidth(), wantExpand ? contentHeight() : pillH);
            normalizeLayers();
            if (!wantExpand) scheduleSleep();
            return;
        }
        wobbleBoost = dp(4);
        beep(wantExpand);
        if (wantExpand) {
            showExpandedLayers(true, 0f);
            compactRow.setVisibility(GONE);
            animateToContent();
        } else {
            animateToPill();
        }
        postDelayed(normalizeRunnable, (long) (420 / Prefs.speed(getContext())));
    }

    /** 目标宽高按内容算，动画一步到位，背景跟着内容变大变小。 */
    private void animateToContent() {
        int toW = contentWidth();
        int toH = contentHeight();
        int fromW = getWidth() > 0 ? getWidth() : pillW;
        int fromH = getHeight() > 0 ? getHeight() : pillH;
        // 起手先压一下再弹出去，动画才有“发力”的感觉
        fromW = Math.max(dp(2), fromW - dp(2));
        fromH = Math.max(dp(2), fromH - dp(3));
        float speed = Prefs.speed(getContext());
        sizeAnim = sizeAnim(fromW, fromH, toW, toH,
                (long) (420 / speed), Spring.DAMPED);
        runContent(true);
    }

    private void animateToPill() {
        int toW = compactWidth();
        int toH = pillH;
        int fromW = getWidth() > 0 ? getWidth() : pillW;
        int fromH = getHeight() > 0 ? getHeight() : pillH;
        // 起手先压一下再弹出去，动画才有“发力”的感觉
        fromW = Math.max(dp(2), fromW - dp(2));
        fromH = Math.max(dp(2), fromH - dp(3));
        float speed = Prefs.speed(getContext());
        sizeAnim = sizeAnim(fromW, fromH, toW, toH,
                (long) (340 / speed), Spring.SOFT);
        runContent(false);
    }

    private ValueAnimator sizeAnim(int fromW, int fromH, int toW, int toH, long ms,
                                   android.view.animation.Interpolator ip) {
        cancelSize();
        wobbleBoost = dp(3);
        final ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(Math.max(120, ms));
        a.setInterpolator(ip);
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator an) {
                float f = (Float) an.getAnimatedValue();
                int w = fromW + (int) ((toW - fromW) * f);
                int h = fromH + (int) ((toH - fromH) * f);
                applyLayout(w, h);
                boolean growing = toW > fromW;
                float base = growing ? 0.04f : 0.3f;
                morph = Math.max(0f, Math.min(1f, base + f * (growing ? 0.96f : 0.7f)));
                compactRow.setAlpha(growing ? Math.max(0f, 1f - f * 2.4f)
                        : Math.min(1f, f * 2.6f));
                if (callVisible) {
                    callBox.setAlpha(growing ? Math.min(1f, f * 1.15f) : Math.max(0f, 1f - f * 1.4f));
                } else {
                    expandBox.setAlpha(growing ? Math.min(1f, f * 1.15f) : Math.max(0f, 1f - f * 1.4f));
                }
                invalidate();
            }
        });
        a.addListener(new AnimatorListenerAdapter() {
            private boolean canceled;

            @Override
            public void onAnimationCancel(Animator an) {
                canceled = true;
            }

            @Override
            public void onAnimationEnd(Animator an) {
                // 被新的动画接管时不能再改显隐，否则会把文字层关掉，只剩一块黑的
                if (canceled) return;
                applyLayout(toW, toH);
                if (toW <= pillW + 2 && toH <= pillH + 2) {
                    expandBox.setVisibility(INVISIBLE);
                    compactRow.setVisibility(VISIBLE);
                    enterCompact();
                } else if (toW <= ballSize() + 2 && toH <= ballSize() + 2) {
                    compactRow.setVisibility(INVISIBLE);
                }
            }
        });
        a.start();
        return a;
    }

    /** 紧凑文字也带模糊地回位。 */
    private void enterCompact() {
        compactText.setDirection(1);
        compactText.setProgress(0.2f);
        ValueAnimator a = ValueAnimator.ofFloat(0.2f, 1f);
        a.setDuration((long) (260 / Prefs.speed(getContext())));
        a.setInterpolator(new PathInterpolator(0.22f, 1f, 0.3f, 1f));
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator an) {
                compactText.setProgress((Float) an.getAnimatedValue());
            }
        });
        a.start();
    }

    private void cancelAnims() {
        cancelSize();
        cancelSlide();
        if (contentAnim != null) {
            contentAnim.cancel();
            contentAnim = null;
        }
    }

    /** 文字带模糊地进入 / 退出（进入自下向中，退出自中向上）。 */
    /** 展开态里换内容：宽度不动时只做一次短促的“换字”，不把文字整段淡没。 */
    private boolean needsResize() {
        int w = getWidth();
        if (w <= 0) return true;
        return Math.abs(contentWidth() - w) > dp(3);
    }

    private void softContent() {
        if (contentAnim != null) {
            contentAnim.cancel();
            contentAnim = null;
        }
        titleView.setDirection(1);
        subView.setDirection(1);
        float from = Math.max(0.9f, contentP);
        contentP = from;
        contentAnim = ValueAnimator.ofFloat(from, 1f);
        contentAnim.setDuration((long) (170 / Prefs.speed(getContext())));
        contentAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                contentP = (Float) a.getAnimatedValue();
                titleView.setProgress(contentP);
                subView.setProgress(contentP);
                invalidate();
            }
        });
        contentAnim.start();
    }

    private void runContent(final boolean enter) {
        if (contentAnim != null) {
            contentAnim.cancel();
            contentAnim = null;
        }
        if (enter) {
            if (contentP >= 0.98f) {
                titleView.snapVisible();
                subView.snapVisible();
                return;
            }
        }
        if (enter) {
            titleView.setDirection(1);
            subView.setDirection(1);
        } else {
            titleView.setDirection(-1);
            subView.setDirection(-1);
        }
        float from = contentP;
        float to = enter ? 1f : 0f;
        float speed = Prefs.speed(getContext());
        contentAnim = ValueAnimator.ofFloat(from, to);
        contentAnim.setDuration((long) ((enter ? 300 : 220) / speed));
        contentAnim.setInterpolator(enter ? new PathInterpolator(0.22f, 1f, 0.3f, 1f)
                : new PathInterpolator(0.4f, 0f, 1f, 0.6f));
        contentAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                float v = (Float) a.getAnimatedValue();
                contentP = v;
                float t = clamp01((v - 0.08f) / 0.70f);
                float s = clamp01((v - 0.26f) / 0.70f);
                titleView.setProgress(t);
                subView.setProgress(s);
                if (callVisible) callBox.setAlpha(Math.min(1f, 0.25f + v));
                else expandBox.setAlpha(Math.min(1f, 0.25f + v));
            }
        });
        contentAnim.start();
    }

    private static float clamp01(float v) {
        return v < 0 ? 0f : (v > 1 ? 1 : v);
    }

    /** 没有内容一段时间：收成球体，然后向上滑出屏幕。 */
    public void sleepAway() {
        if (asleep) return;
        idle.removeCallbacks(sleepRunnable);
        boolean wasExpanded = expanded;
        expanded = false;
        cancelAnims();
        compactText.setDirection(-1);
        compactText.setProgress(0f);

        float speed = Prefs.speed(getContext());
        int fromW = getWidth() > 0 ? getWidth() : pillW;
        int fromH = getHeight() > 0 ? getHeight() : pillH;
        // 起手先压一下再弹出去，动画才有“发力”的感觉
        fromW = Math.max(dp(2), fromW - dp(2));
        fromH = Math.max(dp(2), fromH - dp(3));
        final int to = ballSize();
        final int outY = -(to + baseOffsetY + dp(24));
        animate().cancel();
        setScaleX(1f);
        setScaleY(1f);
        sizeAnim = sizeAnim(fromW, fromH, to, to, (long) (280 / speed),
                new DecelerateInterpolator(1.4f));
        sizeAnim.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator a) {
                // 球体先在原地停 0.5 秒，然后往下一沉，再整颗往上滑出去
                compactRow.setVisibility(INVISIBLE);
                final Runnable dip = new Runnable() {
                    @Override
                    public void run() {
                        slideTo(baseOffsetY + dp(9), 130, new AccelerateInterpolator(1.2f),
                                new Runnable() {
                                    @Override
                                    public void run() {
                                        // 上滑这一段才做“水滴”：纵向拉长 + 横向收窄
                                        setPivotY(0f);
                                        animate().scaleX(0.86f).scaleY(1.12f)
                                                .setDuration((long) (300 / speed))
                                                .setInterpolator(new DecelerateInterpolator(1.4f))
                                                .start();
                                        slideTo(outY, 300, new DecelerateInterpolator(1.8f));
                                    }
                                });
                    }
                };
                idle.postDelayed(dip, 500);
                asleep = true;
            }
        });
        if (wasExpanded) runContent(false);
    }

    /** 有新内容：从上方滑下来，并放大到内容大小。 */
    public void wake() {
        if (!asleep) {
            if (!expanded) {
                setExpanded(true, true);
            }
            return;
        }
        wakeInternal(true);
    }

    /** 从屏幕外落回：expand=true 展开成内容大小，false 只落回紧凑胶囊。 */
    private void wakeInternal(final boolean expand) {
        asleep = false;
        expanded = false;
        cancelAnims();
        animate().cancel();
        setScaleX(1f);
        setScaleY(1f);
        compactRow.setVisibility(VISIBLE);
        showExpandedLayers(false, 0f);
        // 先以球体从上沿外落下来，砸到位置弹一下，再展开成卡片
        final int ball = ballSize();
        morph = 1f;
        applyLayout(ball, ball);
        slide = -(ball + baseOffsetY + dp(30));
        setPivotY(0f);
        setScaleX(0.9f);
        setScaleY(0.9f);
        final float speed = Prefs.speed(getContext());
        animate().scaleX(1f).scaleY(1f).setDuration((long) (260 / speed))
                .setInterpolator(new OvershootInterpolator(1.6f)).start();
        slideTo(baseOffsetY, (long) (330 / speed), new OvershootInterpolator(1.35f),
                new Runnable() {
                    @Override
                    public void run() {
                        if (expand) {
                            setExpanded(true, true);
                        } else {
                            compactText.setDirection(1);
                            compactText.setProgress(0f);
                            compactText.snapVisible();
                        }
                    }
                });
        contentP = 0f;
        wobbleBoost = dp(6);
        normalizeLayers();
    }

    private int expandBoxVisibility(boolean show) {
        return show ? VISIBLE : INVISIBLE;
    }

    private void slideTo(int toY, long ms, android.view.animation.Interpolator ip) {
        slideTo(toY, ms, ip, null);
    }

    private void slideTo(int toY, long ms, android.view.animation.Interpolator ip,
                         final Runnable end) {
        if (slideAnim != null) {
            slideAnim.cancel();
            slideAnim = null;
        }
        final float from = slide;
        final float target = toY - baseOffsetY;
        slideAnim = ValueAnimator.ofFloat(0f, 1f);
        slideAnim.setDuration(Math.max(120, ms));
        slideAnim.setInterpolator(ip);
        slideAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                float f = (Float) a.getAnimatedValue();
                slide = from + (target - from) * f;
                applyLayout(getWidth() > 0 ? getWidth() : pillW,
                        getHeight() > 0 ? getHeight() : pillH);
            }
        });
        if (end != null) {
            slideAnim.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator a) {
                    if (slideAnim == a) end.run();
                }
            });
        }
        slideAnim.start();
    }

    // ---------- 横竖屏切换 ----------

    private boolean orientationBusy;
    private int pendingOffsetDp = -1;
    private Runnable pendingReparent;

    /**
     * 横竖屏切换：不跟着系统瞬间跳到新方向的中间，而是按真岛的走法——
     * 先在原地收成一颗球、向上滑出屏幕，屏幕外换好方向与偏移，再从新方向的顶部中间落回来。
     * 连续旋转时复用同一条序列，落回来的那一刻才读取最新的方向，不会瞬移。
     */
    public void orientationTransition(int offsetDp, Runnable afterHidden) {
        pendingOffsetDp = Math.max(0, offsetDp);
        pendingReparent = afterHidden;
        if (orientationBusy) return;
        if (asleep) {
            baseOffsetY = dp(pendingOffsetDp);
            pendingOffsetDp = -1;
            Runnable r = pendingReparent;
            pendingReparent = null;
            if (r != null) r.run();
            return;
        }
        orientationBusy = true;
        final boolean wasExpanded = expanded;
        expanded = false;
        idle.removeCallbacks(sleepRunnable);
        cancelAnims();
        compactText.setDirection(-1);
        compactText.setProgress(0f);

        float speed = Prefs.speed(getContext());
        int fromW = getWidth() > 0 ? getWidth() : pillW;
        int fromH = getHeight() > 0 ? getHeight() : pillH;
        // 起手先压一下再弹出去，动画才有“发力”的感觉
        fromW = Math.max(dp(2), fromW - dp(2));
        fromH = Math.max(dp(2), fromH - dp(3));
        final int ball = ballSize();
        sizeAnim = sizeAnim(fromW, fromH, ball, ball, (long) (200 / speed),
                new DecelerateInterpolator(1.6f));
        sizeAnim.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator a) {
                if (sizeAnim != a) return;
                compactRow.setVisibility(INVISIBLE);
                expandBox.setVisibility(INVISIBLE);
                final int outY = -(ball + baseOffsetY + dp(30));
                // 转屏也走同一套：收成球 → 停 0.5 秒 → 下沉 → 上滑出屏 → 新方向从顶部下来再展开
                compactRow.setVisibility(INVISIBLE);
                idle.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        slideTo(baseOffsetY + dp(9), 130, new AccelerateInterpolator(1.2f),
                                new Runnable() {
                                    @Override
                                    public void run() {
                                        slideTo(outY, (long) (280 / speed),
                                                new DecelerateInterpolator(1.8f),
                                                new Runnable() {
                                                    @Override
                                                    public void run() {
                                                        landInNewOrientation(wasExpanded);
                                                    }
                                                });
                                    }
                                });
                    }
                }, 500);
            }
        });
    }

    /** 整颗球都在屏幕外：此刻换方向、换偏移，再从新位置落回来。 */
    private void landInNewOrientation(boolean wasExpanded) {
        asleep = true;
        if (pendingOffsetDp >= 0) {
            baseOffsetY = dp(pendingOffsetDp);
            pendingOffsetDp = -1;
        }
        slide = -(ballSize() + baseOffsetY + dp(30));
        applyLayout(ballSize(), ballSize());
        Runnable r = pendingReparent;
        pendingReparent = null;
        if (r != null) r.run();
        orientationBusy = false;
        wakeInternal(wasExpanded);
    }

    private void scheduleSleep() {
        idle.removeCallbacks(sleepRunnable);
        if (keepAwake) return;
        long sec = Prefs.idleSeconds(getContext());
        if (sec <= 0) return;
        idle.postDelayed(sleepRunnable, sec * 1000L);
    }

    /** 充电时钉住展开态，拔掉再恢复原来的自动收回。 */
    public void setKeepAwake(boolean on) {
        if (keepAwake == on) return;
        keepAwake = on;
        if (on) {
            idle.removeCallbacks(autoCollapse);
            idle.removeCallbacks(retractRunnable);
            idle.removeCallbacks(sleepRunnable);
            if (!asleep) setExpanded(true, true);
        } else {
            scheduleSleep();
        }
    }

    public void remeasureExpand() {
        if (asleep || !expanded) return;
        int toW = contentWidth();
        int toH = contentHeight();
        int curW = getWidth() > 0 ? getWidth() : pillW;
        int curH = getHeight() > 0 ? getHeight() : pillH;
        // 尺寸真的变了才动画，否则保持静止（原来每个 tick 都重启一遍，看起来一直在闪）
        if (Math.abs(toW - curW) <= 4 && Math.abs(toH - curH) <= 4) return;
        animateToContent();
    }

    // ---------- 内容 ----------

    public void setItem(Item data) {
        if (data == null) return;
        // 服务每隔几秒就会整体重推一次状态；这里必须比出“真的变了什么”，
        // 否则每次刷新都会重启动画，用户看到的就是不停闪烁、文字一帧亮一帧灭。
        Item prev = item;
        boolean kindChanged = data.kind != prev.kind;
        boolean titleChanged = !eq(data.title, prev.title);
        boolean subChanged = !eq(data.subtitle, prev.subtitle);
        boolean compactChanged = !eq(data.compact, prev.compact);
        boolean hasActionChanged = !eq(data.leftAction, prev.leftAction)
                || !eq(data.rightAction, prev.rightAction);
        boolean progressChanged = (data.progress >= 0f) != (prev.progress >= 0f)
                || Math.abs(data.progress - prev.progress) > 0.002f;
        // 计时器那种每秒刷一次的副标题只换字，不重放整段动画，否则一秒闪一下
        // 进度（每秒变一次）不算“换了内容”：只重画进度条，绝不重放切换动画
        boolean contentChanged = kindChanged || titleChanged || hasActionChanged;

        item = data;
        boolean wasCall = callVisible;
        callVisible = data.kind == Item.KIND_CALL;
        if (callVisible) {
            String who = data.caller != null && data.caller.length() > 0 ? data.caller
                    : (data.title != null && data.title.length() > 0 ? data.title : "");
            callName.setText(who);
            callState.setText(data.subtitle == null || data.subtitle.length() == 0
                    ? getContext().getString(R.string.compact_call) : data.subtitle);
            callTime.setText(data.callWhen == null ? "" : data.callWhen);
            callAvatar.setAppIcon(data.callIcon);
        }

        if (data.callIcon != null) {
            expandIcon.setImageDrawable(data.callIcon);
            expandIcon.setVisibility(VISIBLE);
            expandGlyph.setVisibility(INVISIBLE);
        } else {
            expandIcon.setVisibility(GONE);
            expandGlyph.setVisibility(VISIBLE);
        }
        compactGlyph.setGlyph(data.glyph);
        expandGlyph.setGlyph(data.kind == Item.KIND_NOTIF && data.callIcon == null
                ? GlyphView.PERSON : data.glyph);
        if (compactChanged || kindChanged) compactText.setText(data.compact);
        if (titleChanged || kindChanged) titleView.setText(data.title);
        if (subChanged || kindChanged) subView.setText(data.subtitle);

        // 只有真的换了活动 / 换了标题才做模糊过渡；倒计时这类逐秒变化直接换字
        boolean compactVisible = kindChanged || titleChanged;
        if (compactVisible && !expanded && !asleep) {
            // 换歌 / 换状态：文字先虚化一下再凝实，避免硬切
            compactText.setDirection(1);
            compactText.setProgress(0.18f);
            ValueAnimator fade = ValueAnimator.ofFloat(0.18f, 1f);
            compactFade = fade;
            fade.setDuration((long) (300 / Prefs.speed(getContext())));
            fade.setInterpolator(new PathInterpolator(0.2f, 0.9f, 0.25f, 1f));
            fade.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator an) {
                    compactText.setProgress((Float) an.getAnimatedValue());
                }
            });
            fade.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator an) {
                    if (compactFade == an) compactFade = null;
                }
            });
            fade.start();
        }

        subView.setVisibility(data.subtitle != null && data.subtitle.length() > 0 ? VISIBLE : GONE);

        waveBars.setVisible(data.kind == Item.KIND_MUSIC);
        pulseRings.setVisible(data.kind == Item.KIND_CALL);

        boolean hasLeft = data.leftAction != null;
        boolean hasRight = data.rightAction != null;
        leftBtn.setVisibility(hasLeft ? VISIBLE : GONE);
        rightBtn.setVisibility(hasRight ? VISIBLE : GONE);
        boolean hasAlt = data.altAction != null && data.altAction.length() > 0;
        altBtn.setVisibility(hasAlt ? VISIBLE : GONE);
        if (hasAlt) {
            altBtn.setText(data.altAction);
            altBtn.setTextColor(0xFFF2FBF8);
            fill(altBtn, 0x26FFFFFF, dp(10));
        }
        if (hasLeft && (!eq(data.leftAction, prev.leftAction) || kindChanged)) {
            leftBtn.setText(data.leftAction);
            leftBtn.setTextColor(0xFF0E2C24);
            fill(leftBtn, 0xFFEAFBF5, dp(10));
        }
        if (hasRight && (!eq(data.rightAction, prev.rightAction) || kindChanged)) {
            rightBtn.setText(data.rightAction);
            rightBtn.setTextColor(0xFFF2FBF8);
            fill(rightBtn, 0x26FFFFFF, dp(10));
        }

        progressTrack.setVisibility(data.progress >= 0f ? VISIBLE : GONE);
        progressFill.setVisibility(GONE);
        // 电量/进度这类每秒都在变的数值必须每次都重算，否则会一直停在第一次的宽度（0%）
        applyProgress();

        if (data.quiet) {
            if (!expanded && !asleep) {
                idle.removeCallbacks(sleepRunnable);
            }
            // 什么任务都没挂、只剩电量：这才是“真正空闲”，到点收回收起态
            if (expanded && data.kind == Item.KIND_BATTERY) {
                idle.removeCallbacks(autoCollapse);
                idle.postDelayed(autoCollapse, Math.max(1200,
                        Prefs.autoCollapseMs(getContext())));
            }
        } else if (data.alert) {
            // 只弹一次：已经展开且内容没变就别再重启动画
            idle.removeCallbacks(sleepRunnable);
            idle.removeCallbacks(autoCollapse);
            if (asleep) {
                wake();
            } else if (!expanded) {
                setExpanded(true, true);
            } else if (contentChanged) {
                if (needsResize()) animateToContent();
                softContent();
            }
            idle.postDelayed(autoCollapse, Math.max(1200,
                    Prefs.autoCollapseMs(getContext())) + 1200);
        } else {
            idle.removeCallbacks(sleepRunnable);
            if (expanded && contentChanged) {
                if (needsResize()) animateToContent();
                softContent();
            }
            // 播放音乐时岛保持展开，不自动收回；只有用户自己点收才收
            if (data.kind == Item.KIND_MUSIC) {
                idle.removeCallbacks(autoCollapse);
            }
        }

        // 换歌时如果内容停在透明帧，下一帧直接把文字提回来，避免出现一整块黑胶囊
        if (expanded && !asleep && contentP < 0.05f
                && (contentAnim == null || !contentAnim.isRunning())) {
            contentP = 1f;
            showExpandedLayers(true, 1f);
            titleView.snapVisible();
            subView.snapVisible();
        }
        if (wasCall != callVisible && expanded && !asleep) {
            animateToContent();
        }
        invalidate();
        removeCallbacks(normalizeRunnable);
        postDelayed(normalizeRunnable, 450);
    }

    private final Runnable normalizeRunnable = new Runnable() {
        @Override
        public void run() {
            normalizeLayers();
        }
    };

    private static boolean eq(String a, String b) {
        return a == null ? b == null : a.equals(b);
    }

    // ---------- 触摸：压扁回弹 ----------

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getRawX();
                downY = e.getRawY();
                downAt = System.currentTimeMillis();
                idle.removeCallbacks(sleepRunnable);
                animate().cancel();
                animate().scaleX(1.05f).scaleY(0.93f).setDuration(90).start();
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            case MotionEvent.ACTION_MOVE: {
                if (item == null) return true;
                float dy = e.getRawY() - downY;
                float dx = e.getRawX() - downX;
                if (Math.abs(dx) > Math.abs(dy) * 1.4f) return true;
                int fromW = compactWidth();
                int fromH = pillH;
                int toW = contentWidth();
                int toH = contentHeight();
                if (!expanded) {
                    if (dy < -dp(8)) {
                        draggingSize = true;
                        dragProgress = Math.min(1f, -dy / dp(120));
                        applyLayout((int) (fromW + (toW - fromW) * ease(dragProgress)),
                                (int) (fromH + (toH - fromH) * ease(dragProgress)));
                        showExpandedLayers(dragProgress > 0.35f, dragProgress);
                    }
                } else {
                    if (dy > dp(8)) {
                        draggingSize = true;
                        dragProgress = Math.min(1f, dy / dp(120));
                        applyLayout((int) (toW + (fromW - toW) * ease(dragProgress)),
                                (int) (toH + (fromH - toH) * ease(dragProgress)));
                        showExpandedLayers(dragProgress < 0.55f, 1f - dragProgress);
                    }
                }
                return true;
            }
            case MotionEvent.ACTION_CANCEL:
                dragP = -1f;
                springBack();
                return true;
            case MotionEvent.ACTION_UP:
                if (draggingSize) {
                    draggingSize = false;
                    boolean nowExpanded = !expanded
                            ? dragProgress > 0.35f
                            : dragProgress < 0.6f;
                    dragProgress = 0f;
                    lastDragEndAt = System.currentTimeMillis();
                    setExpanded(nowExpanded, true);
                    resetTapTimer();
                    return true;
                }
                springBack();
                float dx = e.getRawX() - downX;
                float dy = e.getRawY() - downY;
                long dt = System.currentTimeMillis() - downAt;
                if (asleep) {
                    wake();
                    return true;
                }
                if (Math.abs(dx) > dp(36) && Math.abs(dx) > Math.abs(dy) * 1.6f && dt < 520) {
                    wobbleBoost = dp(5);
                    host.onSwipe(dx > 0 ? -1 : 1);
                } else if (dragP >= 0f) {
                    boolean wantExpand = dragP > 0.42f;
                    dragP = -1f;
                    lastDragEndAt = System.currentTimeMillis();
                    setExpanded(wantExpand, true);
                    return true;
                } else if (Math.abs(dx) < dp(12) && Math.abs(dy) < dp(12) && dt < 420
                        && System.currentTimeMillis() - lastDragEndAt > 260) {
                    // 收起状态点一下：先正常展开（计时、电量、音乐都一样，不跳任何页面）
                    if (!expanded) {
                        setExpanded(true, true);
                        resetTapTimer();
                        return true;
                    }
                    // 已经展开，再点一下：原地放大成悬浮面板（音乐页 / 消息 / 快捷开关）
                    host.onAction("panel");
                }
                return true;
            default:
                return super.onTouchEvent(e);
        }
    }

    /** 拖动时的中间态：宽度/高度按进度插值，内容跟着淡入淡出。 */
    private void applyDrag(float p) {
        cancelSize();
        int cw = compactWidth();
        int ch = pillH;
        int ew = contentWidth();
        int eh = contentHeight();
        int w = (int) (cw + (ew - cw) * p);
        int h = (int) (ch + (eh - ch) * p);
        applyLayout(w, h);
        boolean grow = p > 0.5f;
        morph = Math.max(0f, Math.min(1f, p));
        compactRow.setAlpha(1f - p);
        if (callVisible) callBox.setAlpha(p);
        else expandBox.setAlpha(p);
        invalidate();
    }

    private float dragP = -1f;
    /** 展开态右下角那行签名，空了就不画。 */
    private String signature = "";
    private android.media.ToneGenerator tone;
    /** 刚拖完的 260ms 内不认点击，避免拖一下又误开面板。 */
    private long lastDragEndAt = 0L;

    private void springBack() {
        animate().cancel();
        animate().scaleX(1f).scaleY(1f).setDuration(280)
                .setInterpolator(new OvershootInterpolator(2.4f)).start();
    }

    /** 拖拽用的缓动：两端慢、中间快，松手不突兀。 */
    private float ease(float t) {
        return t < 0.5f ? 2f * t * t : 1f - (float) Math.pow(-2f * t + 2f, 2) / 2f;
    }

    private int dp(float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                getResources().getDisplayMetrics());
    }

    public void release() {
        cancelAnims();
        idle.removeCallbacksAndMessages(null);
        stopTick();
    }

    // ---------- 音乐波形 / 来电圆环 ----------

    private static class WaveBars extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float[] amp = new float[9];
        private float t = 0f;
        private int tint = 0xFFBFF5E3;
        private boolean inited;

        WaveBars(Context c) {
            super(c);
            paint.setStyle(Paint.Style.FILL);
        }

        void setTint(int color) {
            tint = color;
            invalidate();
        }

        void setVisible(boolean v) {
            setVisibility(v ? VISIBLE : GONE);
        }

        void step(float dt, float speed, boolean playing) {
            if (getVisibility() != VISIBLE) return;
            t += dt * (playing ? 5.2f : 1.8f) * speed;
            if (!inited) {
                for (int i = 0; i < amp.length; i++) amp[i] = (float) (0.35 + 0.4 * Math.random());
                inited = true;
            }
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int n = amp.length;
            float w = getWidth();
            float h = getHeight();
            if (w <= 0 || h <= 0) return;
            float step = w / (n + 1);
            float barW = Math.min(step * 0.55f, h * 0.28f);
            paint.setColor(tint);
            for (int i = 0; i < n; i++) {
                float v = 0.25f + 0.75f * (float) Math.abs(Math.sin(t + i * 0.55f));
                v = v * (0.55f + 0.45f * amp[i]);
                float barH = Math.max(barW * 1.4f, h * v);
                float cx = step * (i + 0.5f);
                float left = cx - barW / 2f;
                canvas.drawRoundRect(new RectF(left, (h - barH) / 2f, left + barW, (h + barH) / 2f),
                        barW / 2f, barW / 2f, paint);
            }
        }
    }

    private static class PulseRings extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float t = 0f;
        private int tint = 0xFFBFF5E3;
        private float density = 1f;

        PulseRings(Context c) {
            super(c);
            paint.setStyle(Paint.Style.STROKE);
            density = c.getResources().getDisplayMetrics().density;
        }

        void setTint(int color) {
            tint = color;
        }

        void setVisible(boolean v) {
            setVisibility(v ? VISIBLE : GONE);
        }

        void step(float dt, float speed) {
            if (getVisibility() != VISIBLE) return;
            t += dt * 1.35f * speed;
            if (t > 1f) t -= 1f;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth();
            float h = getHeight();
            if (w <= 0 || h <= 0) return;
            paint.setStrokeWidth(1.4f * density);
            for (int i = 0; i < 3; i++) {
                float pr = (t + i / 3f) % 1f;
                float r = (h * 0.22f) + pr * (h * 0.72f);
                int alpha = (int) ((1f - pr) * 120);
                paint.setColor((tint & 0x00FFFFFF) | (alpha << 24));
                canvas.drawCircle(w / 2f, h / 2f, r, paint);
            }
        }
    }
}
