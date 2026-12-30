package com.clearblue.furrygamehub.ui;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.page.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.edition.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * 主页入口：16 条文字沿一个大圈顺时针转。
 *
 * 那 4 条内容（游戏清单 / AI 官网 / Furry 网站 / 插件中心）各复制 4 份排成 16 条，
 * 4 条为一组共 4 组；圆上一圈 16 个位置，每格 22.5°，转满 16 格正好回到第一条。
 *
 * 轮到的那条停在正下方（横屏停在正左边）并放大、字色最重；左右（横屏是上下）各一条略小略淡；
 * 其余的**全部隐藏**（透明到 0，连底也不留），转到旁边才慢慢显出来——任何时刻只看得到三条。
 *
 * 圈上只有「序号 + 标题 + 说明」这一层文字，没有卡片、没有叠层、没有底圈。
 * 每 1.5 秒转一格；按住某条才浮出一层浅底，松手即消失。
 */
public class CardBoard extends FrameLayout {

    /** 自动轮换周期：每 1.5 秒转到下一格。 */
    public static final long PERIOD_MS = 1500;

    /** 那 4 条内容的顺序。 */
    public static final int[] CYCLE_ORDER = {0, 1, 2, 3};

    /** 一组几条：8 条不同内容。 */
    public static final int GROUP_SIZE = 8;
    /** 一共几组，也就是同一份内容复制几遍：2 组 × 8 条 = 仍旧 16 格。 */
    public static final int GROUPS = 2;
    /** 圈上的位置数：4 × 4 = 16。 */
    public static final int TOTAL = GROUP_SIZE * GROUPS;

    /** 相邻两条之间隔多少度。 */
    private static final float STEP_DEG = 360f / TOTAL;

    /** 转动过渡时长（乘「设置 → 动画速度」）。 */
    private static final long TRANSITION_MS = 620;

    /** 8 条文案，复制 2 遍排成 16 条。 */
    private static final int[] TITLE_RES = {
            R.string.card_title_apps, R.string.card_title_ai,
            R.string.card_title_furry, R.string.card_title_plug,
            R.string.card_title_me, R.string.card_title_users,
            R.string.card_title_sign, R.string.card_title_set};
    private static final int[] DESC_RES = {
            R.string.card_apps_desc, R.string.card_ai_desc,
            R.string.card_furry_desc, R.string.card_plug_desc,
            R.string.card_me_desc, R.string.card_users_desc,
            R.string.card_sign_desc, R.string.card_set_desc};

    /** 这一格单独开页（不是切底栏页签）时的标记。 */
    private static final int OPEN_SIGN = -1;

    /** 每条点开哪一栏，按它在 8 条里的位置。 */
    public static final int[] TAB = {
            Pages.TAB_APPS, Pages.TAB_AI, Pages.TAB_FURRY, Pages.TAB_PLUGINS,
            Pages.TAB_ME, Pages.TAB_USERS, OPEN_SIGN, Pages.TAB_SETTINGS};

    /** 一条文字的宽度（相对面板宽）。 */
    private static final float ITEM_W = 0.340f;
    private static final float SIDE_W = 0.285f;
    /** 焦点到左右两条中心的横向距离（占面板宽），三条挨得近才像一个圈上的相邻格。 */
    private static final float SIDE_GAP = 0.310f;
    /** 一条文字的高度（相对面板高），另有绝对上限。 */
    /** 圈的半径几乎铺满面板，只留一条文字的余量，视觉上圈更大。 */

    /** 竖屏面板高度比例：接近正方形，圈才圆得起来。 */
    public static final float PORTRAIT_H = 0.460f;
    /** 面板高度上限。 */
    private static final float MAX_H_DP = 250f;
    /** 一条文字的高度上限。 */
    private static final float MAX_IH_DP = 130f;

    private final Activity activity;
    private final Palette palette;
    private final Pages.Host host;
    private final float factor;
    private final float heightFactor;
    /** 横屏：焦点落在正左边；竖屏：焦点落在正下方。 */
    private final boolean leftFocus;

    private final View[] items = new View[TOTAL];
    private final TextView[] tags = new TextView[TOTAL];
    private final TextView[] titles = new TextView[TOTAL];
    private final TextView[] descs = new TextView[TOTAL];

    /** 每条当前的角度：正下方 90°（横屏正左边 180°），顺时针递增。 */
    private final float[] angle = new float[TOTAL];
    private final int[] order = new int[TOTAL];

    private int active;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            /* 翻页过程中被搭在临时轨道里、或被盖在下层不显示时不转：
               否则同一时刻有好几个实例在跑，记下的位置会被它们互相覆盖 */
            if (isShown()) advance();
            else syncToMemory();
            schedule();
        }
    };

    public CardBoard(Activity a, Palette p) {
        this(a, p, null);
    }

    public CardBoard(Activity a, Palette p, Pages.Host host) {
        this(a, p, host, PORTRAIT_H, false);
    }

    /**
     * @param heightFactor 面板高度相对宽度的比例
     * @param leftFocus    横屏为 true：焦点落在正左边
     */
    public CardBoard(Activity a, Palette p, Pages.Host host, float heightFactor, boolean leftFocus) {
        super(a);
        activity = a;
        palette = p;
        this.host = host;
        this.heightFactor = heightFactor;
        this.leftFocus = leftFocus;
        factor = LocaleHelper.animFactor(a);
        setWillNotDraw(true);
        setChildrenDrawingOrderEnabled(true);
        setClipChildren(false);
        setClipToPadding(false);

        /* 轮到哪里是记着的：切到别的页面再回来，还停在上次那一格继续转 */
        java.util.Arrays.fill(wasTitle, 1);
        java.util.Arrays.fill(wasDesc, 1);
        java.util.Arrays.fill(wasTag, 1);
        java.util.Arrays.fill(wasTsize, -1f);
        java.util.Arrays.fill(wasDsize, -1f);
        java.util.Arrays.fill(wasGsize, -1f);

        active = ((lastActive % TOTAL) + TOTAL) % TOTAL;
        for (int i = 0; i < TOTAL; i++) {
            angle[i] = focusDeg() - active * STEP_DEG + i * STEP_DEG;
            addView(item(i));
        }
        bind();
    }

    private float focusDeg() {
        return leftFocus ? 180f : 90f;
    }

    // ---------- 一条文字 ----------

    private View item(final int index) {
        final Activity a = activity;

        LinearLayout box = Ui.col(a);
        box.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.CENTER_VERTICAL);
        box.setClickable(true);
        box.setFocusable(true);
        items[index] = box;

        box.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                open(index);
            }
        });
        /* 只有按住的时候才浮出一层浅底，一松手就撤掉 */
        box.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        v.setBackground(pressed());
                        break;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        v.setBackground(null);
                        break;
                    default:
                        break;
                }
                return false;
            }
        });

        TextView tag = Ui.tv(a, "", 10.5f, palette.textSub, true);
        tag.setIncludeFontPadding(false);
        tag.setGravity(Gravity.CENTER_HORIZONTAL);
        tags[index] = tag;
        box.addView(tag);

        TextView title = Ui.tv(a, "", 20, palette.text, true);
        title.setGravity(Gravity.CENTER_HORIZONTAL);
        title.setMaxLines(2);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setPadding(0, Ui.dp(a, 4), 0, 0);
        titles[index] = title;
        box.addView(title);

        TextView desc = Ui.tv(a, "", 12, palette.textSub);
        desc.setGravity(Gravity.CENTER_HORIZONTAL);
        desc.setMaxLines(2);
        desc.setLineSpacing(Ui.dp(a, 3), 1f);
        desc.setPadding(0, Ui.dp(a, 6), 0, 0);
        descs[index] = desc;
        box.addView(desc);

        /* 内容就是那 4 条复制 4 遍，序号仍从 01 排到 16 */
        tag.setText(index < 9 ? "0" + (index + 1) : Integer.toString(index + 1));
        title.setText(a.getString(TITLE_RES[index % GROUP_SIZE]));
        desc.setText(a.getString(DESC_RES[index % GROUP_SIZE]));
        return box;
    }

    /** 点某一格：大部分是切底栏页签，「签到」那条单独开签到页。 */
    private void open(int index) {
        int tab = TAB[((index % GROUP_SIZE) + GROUP_SIZE) % GROUP_SIZE];
        if (tab == OPEN_SIGN) {
            SignActivity.open(activity);
            return;
        }
        if (host != null) host.openTab(tab);
    }

    private android.graphics.drawable.Drawable pressed() {
        /* 按压底色跟着风格走：新春换成淡金，别在宣纸上冒薄荷绿。 */
        return Ui.bg(activity, Ui.tint(activity, (palette.primary & 0x00FFFFFF)
                | (palette.dark ? 0x24FFFFFF : 0x1A16B98C)), 14);
    }

    private void bind() {
        place();
    }

    // ---------- 对外 ----------

    /** 当前转到第几条（0–15）。 */
    /** 上一次停在哪一格（静态记住，页面重建后接着转）。 */
    private static int lastActive;

    /** 把指针拉回上一次记住的那一格（页面重新显示时对齐用）。 */
    public void syncToMemory() {
        int want = ((lastActive % TOTAL) + TOTAL) % TOTAL;
        if (active != want) {
            active = want;
            for (int i = 0; i < TOTAL; i++) {
                angle[i] = focusDeg() - active * STEP_DEG + i * STEP_DEG;
            }
            place();
        }
    }

    /** 清掉记忆（测试用；正式使用时只在进程重启时归零）。 */
    static void resetMemory() {
        lastActive = 0;
    }


    /** 第 i 条属于哪一栏：内容 4 条循环，按 i % 4 取。 */
    public int tabAt(int i) {
        return TAB[((i % GROUP_SIZE) + GROUP_SIZE) % GROUP_SIZE];
    }


    /** 第 i 条相对焦点差几格（连续量，转的时候是小数，范围 -8 … 8）。 */
    public float relative(int i) {
        float norm = ((angle[i] - focusDeg()) % 360f + 360f) % 360f;
        float u = norm / STEP_DEG;
        if (u > 8f) u -= 16f;
        return u;
    }


    /** 第 i 条当前缩放：焦点最大，左右各一条略小。 */
    public float scaleOf(int i) {
        return 1f - 0.18f * Math.min(1f, Math.abs(relative(i)));
    }

    /**
     * 第 i 条当前不透明度：焦点最实、紧挨着的左右各一条略淡，
     * 再往外（超过一格半）直接归零——静止时正好只看到三条，其余连透明度都不给。
     */
    public float alphaOf(int i) {
        float u = Math.abs(relative(i));
        if (u >= 1.6f) return 0f;
        float near = 1f - 0.20f * Math.min(1f, u);
        float fade = u <= 1f ? 1f : Math.max(0f, (1.6f - u) / 0.6f);
        return near * fade;
    }

    /** 顺时针转一格：16 条一起转 22.5°。 */
    public void advance() {
        active = (active + 1) % TOTAL;
        lastActive = active;
        spin(-STEP_DEG);
    }

    // ---------- 转动 ----------

    private long spinStart;
    private int spinDur;
    private float spinDeg;
    private float spinApplied;

    /** 顺时针转一格：自己排队的小步进（约 60fps），不申请帧回调。 */
    private void spin(float deg) {
        ui.removeCallbacks(step);
        spinDeg = deg;
        spinApplied = 0f;
        spinDur = (int) (TRANSITION_MS * (factor <= 0f ? 1f : factor));
        if (spinDur <= 0) {
            applySpin(1f);
            return;
        }
        spinStart = SystemClock.uptimeMillis();
        ui.post(step);
    }

    private final Runnable step = new Runnable() {
        @Override
        public void run() {
            float k = spinDur <= 0 ? 1f : (SystemClock.uptimeMillis() - spinStart) / (float) spinDur;
            if (k > 1f) k = 1f;
            applySpin(k);
            if (k < 1f) ui.postDelayed(this, 16);
        }
    };

    private void applySpin(float k) {
        float eased = (float) (0.5 * (1 - Math.cos(Math.PI * Math.min(1f, k))));
        float target = spinDeg * eased;
        float delta = target - spinApplied;
        spinApplied = target;
        if (delta != 0f) {
            for (int i = 0; i < TOTAL; i++) angle[i] += delta;
        }
        place();
        if (k >= 1f) invalidate();
    }

    private void schedule() {
        ui.removeCallbacks(tick);
        ui.postDelayed(tick, PERIOD_MS);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        schedule();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        ui.removeCallbacks(tick);
        ui.removeCallbacks(step);
    }

    // ---------- 摆放 ----------

    private void place() {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        int ih = itemHeight(h);
        int ihSide = sideHeight(h);
        int iwBig = Math.round(w * ITEM_W);
        int iwSmall = Math.round(w * SIDE_W);

        /* 横屏：焦点在正左、上下两条往右抬；竖屏焦点压在下面，左右两条略微抬高 */
        float fx = leftFocus ? iwBig / 2f : w / 2f;
        float fy = leftFocus ? h / 2f : h - ih / 2f - Ui.dp(getContext(), 2);
        float fySide = leftFocus ? fy : fy - ih * 0.26f;
        float gap = leftFocus ? h / 2f - ih / 2f : w * SIDE_GAP;
        float lift = leftFocus ? (w - iwBig) / 2f : 0f;

        for (int i = 0; i < TOTAL; i++) {
            float u = relative(i);
            float side = u < 0 ? -1f : 1f;
            float au = Math.min(1.4f, Math.abs(u));
            float ax;
            float ay;
            if (au <= 1f) {
                /* 焦点 → 左右（或上下）那一条：沿一段弧滑过去，看着像在圈上走 */
                float t = au;
                if (leftFocus) {
                    float p0x = fx;
                    float p0y = fy + side * 0f;
                    float c1x = fx + lift * 0.55f;
                    float c1y = fy + side * gap * 0.62f;
                    float p1x = fx + lift;
                    float p1y = fy + side * gap;
                    float k = 1f - t;
                    ax = k * k * p0x + 2f * k * t * c1x + t * t * p1x;
                    ay = k * k * p0y + 2f * k * t * c1y + t * t * p1y;
                } else {
                    /* 竖屏：焦点居中偏下，左右两条微微抬高，沿一条很浅的弧滑过去 */
                    ax = fx + side * gap * t;
                    ay = fy + (fySide - fy) * t;
                }
            } else {
                /* 再往外那几条顺着同一段弧继续走远，反正已经透明 */
                float extra = au - 1f;
                if (leftFocus) {
                    ax = fx + lift + extra * lift * 0.45f;
                    ay = fy + side * (gap + extra * gap * 0.45f);
                } else {
                    ax = fx + side * (gap + extra * gap * 0.45f);
                    ay = fySide;
                }
            }

            View v = items[i];
            float alpha = alphaOf(i);
            if (alpha <= 0.02f) {
                /* 已经透明到看不见：不再排位置、不再设缩放，
                   转盘每帧要跑 60 次，这一步省下来的正是最贵的那部分 */
                if (v.getVisibility() != INVISIBLE) v.setVisibility(INVISIBLE);
                continue;
            }
            if (v.getVisibility() != VISIBLE) v.setVisibility(VISIBLE);

            boolean isFocus = Math.abs(u) <= 0.5f;
            int iw = leftFocus || isFocus ? iwBig : iwSmall;
            int ivh = leftFocus || isFocus ? ih : ihSide;
            int left = Math.round(ax - iw / 2f);
            int top = Math.round(ay - ivh / 2f);
            v.layout(left, top, left + iw, top + ivh);

            v.setScaleX(scaleOf(i));
            v.setScaleY(scaleOf(i));
            v.setAlpha(alpha);
        }
        stamp++;
        paint();
    }

    /* 上一次写进去的颜色与字号：值没变就不重复 set（setTextSize 会触发重新测量） */
    private final int[] wasTitle = new int[TOTAL];
    private final int[] wasDesc = new int[TOTAL];
    private final int[] wasTag = new int[TOTAL];
    private final float[] wasTsize = new float[TOTAL];
    private final float[] wasDsize = new float[TOTAL];
    private final float[] wasGsize = new float[TOTAL];

    /** 焦点那条用最重的字色，旁边的淡一些。看不见的那几条不碰，省的正是重新排版。 */
    private void paint() {
        int descBase = blend(palette.textSub, palette.surface, 0.35f);
        float tf = leftFocus ? 21f : 20f;
        for (int i = 0; i < TOTAL; i++) {
            if (alphaOf(i) <= 0.02f) continue;
            float u = Math.abs(relative(i));
            float k = 1f - Math.min(1f, u);
            setColor(titles[i], blend(palette.textSub, palette.text, k), wasTitle, i);
            setColor(descs[i], blend(descBase, palette.textSub, k), wasDesc, i);
            setColor(tags[i], blend(palette.textSub, palette.primary, k), wasTag, i);
            /* 旁边两条占的地方窄，字号跟着收一点，免得字被裁掉 */
            boolean focus = u <= 0.5f;
            setSize(titles[i], focus ? tf : 15f, wasTsize, i);
            setSize(descs[i], focus ? 12.5f : 9.5f, wasDsize, i);
            setSize(tags[i], focus ? 10f : 9f, wasGsize, i);
        }
    }

    private static void setColor(TextView tv, int color, int[] was, int i) {
        if (was[i] == color) return;
        was[i] = color;
        tv.setTextColor(color);
    }

    private static void setSize(TextView tv, float size, float[] was, int i) {
        if (was[i] == size) return;
        was[i] = size;
        tv.setTextSize(size);
    }

    private static int blend(int from, int to, float k) {
        if (k <= 0f) return from;
        if (k >= 1f) return to;
        int al = (int) (((from >>> 24) & 0xFF) + (((to >>> 24) & 0xFF) - ((from >>> 24) & 0xFF)) * k);
        int r = (int) (((from >> 16) & 0xFF) + (((to >> 16) & 0xFF) - ((from >> 16) & 0xFF)) * k);
        int g = (int) (((from >> 8) & 0xFF) + (((to >> 8) & 0xFF) - ((from >> 8) & 0xFF)) * k);
        int b = (int) ((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * k);
        return (al << 24) | (r << 16) | (g << 8) | b;
    }

    /**
     * 一条文字的高度：竖屏按面板比例算（另有上限），
     * 横屏是「左边焦点 + 上下各一条」三段平分，取面板高的三分之一。
     */
    private int itemHeight(int panelH) {
        if (leftFocus) return Math.round(panelH / 3f);
        float cap = Ui.dp(getContext(), MAX_IH_DP);
        return Math.round(Math.min(panelH * 0.86f, cap));
    }

    /** 旁条比焦点矮一截，字也小，错开之后看着像圈上相邻的两格。 */
    private int sideHeight(int panelH) {
        if (leftFocus) return Math.round(panelH / 3f);
        return Math.round(itemHeight(panelH) * 0.78f);
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec);
        float capH = Ui.dp(getContext(), leftFocus ? 340f : MAX_H_DP);
        int h = Math.min(Math.round(w * heightFactor), Math.round(capH));
        setMeasuredDimension(w, h);
        int iwBig = Math.round(w * ITEM_W);
        int iwSmall = Math.round(w * SIDE_W);
        int ih = itemHeight(h);
        int ihSide = sideHeight(h);
        /* 每个格子按它自己的宽高量（焦点宽高、旁边窄矮），否则侧边那条会按大格子排版后被裁字 */
        for (int i = 0; i < getChildCount(); i++) {
            boolean focus = leftFocus || Math.abs(relative(i)) <= 0.5f;
            int cw = focus ? iwBig : iwSmall;
            int ch = focus ? ih : ihSide;
            getChildAt(i).measure(MeasureSpec.makeMeasureSpec(cw, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(ch, MeasureSpec.EXACTLY));
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        place();
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        place();
    }

    /**
     * 淡的先画、焦点后画，视觉上焦点压在上面。
     * 排序结果每帧只算一次（以前每个子 View 各排一遍，16 个就是 16 次双层循环）。
     */
    private int stamp;
    private int sortedStamp = -1;

    @Override
    protected int getChildDrawingOrder(int childCount, int drawingPosition) {
        if (sortedStamp != stamp) {
            sortedStamp = stamp;
            for (int i = 0; i < TOTAL; i++) order[i] = i;
            for (int i = 1; i < TOTAL; i++) {
                int cur = order[i];
                float a = alphaOf(cur);
                int j = i - 1;
                while (j >= 0 && alphaOf(order[j]) > a) {
                    order[j + 1] = order[j];
                    j--;
                }
                order[j + 1] = cur;
            }
        }
        return order[Math.min(drawingPosition, TOTAL - 1)];
    }
}
