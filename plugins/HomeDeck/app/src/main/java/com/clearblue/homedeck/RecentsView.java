package com.clearblue.homedeck;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * HomeDeck 自己的后台/最近任务视图。
 * 卡片从左侧带着向屏幕内部的 3D 倾斜出现；上下滑动一次切一张，向左滑清除当前卡片。
 * Android 不允许普通应用静默替换系统最近任务键，所以这里作为桌面内置后台入口。
 */
final class RecentsView extends FrameLayout {

    interface Host {
        void launch(String pkg);
        void closeRecents();
    }

    private final Host host;
    private final FrameLayout stage;
    private final TextView empty;
    private final List<AppInfo> apps = new ArrayList<>();
    private int index;
    private float downX, downY;
    private boolean moved;

    RecentsView(Context c, Host host) {
        super(c);
        this.host = host;
        setBackgroundColor(0xE6070A0E);
        setClickable(true);
        setOnClickListener(v -> host.closeRecents());

        stage = new FrameLayout(c);
        stage.setClickable(false);
        addView(stage, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        empty = new TextView(c);
        empty.setText("没有最近使用的应用");
        empty.setTextColor(0x99FFFFFF);
        empty.setTextSize(14);
        empty.setGravity(Gravity.CENTER);
        addView(empty, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        TextView tip = new TextView(c);
        tip.setText("上下滑切换 · 向左滑清除 · 点右侧空白返回桌面");
        tip.setTextColor(0x77FFFFFF);
        tip.setTextSize(10.5f);
        tip.setGravity(Gravity.CENTER);
        LayoutParams tlp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        tlp.gravity = Gravity.BOTTOM;
        tlp.bottomMargin = dp(18);
        addView(tip, tlp);
    }

    void show(List<AppInfo> list) {
        apps.clear();
        if (list != null) apps.addAll(list);
        index = 0;
        setAlpha(0f);
        setTranslationX(-dp(24));
        animate().alpha(1f).translationX(0f).setDuration(220).start();
        buildStage();
    }

    private void buildStage() {
        stage.removeAllViews();
        empty.setVisibility(apps.isEmpty() ? VISIBLE : GONE);
        if (apps.isEmpty()) return;
        int count = Math.min(3, apps.size());
        for (int j = count - 1; j >= 0; j--) {
            int pos = index + j;
            if (pos >= apps.size()) continue;
            View card = card(apps.get(pos), j == 0);
            stage.addView(card, cardLp(j));
            if (j == 0) {
                card.setAlpha(0f);
                card.setTranslationX(-getWidth() * 0.85f);
                card.setRotationY(30f);
                card.animate().alpha(1f).translationX(0f).rotationY(0f)
                        .setDuration(260).start();
            } else {
                card.setAlpha(0.35f - j * 0.08f);
                card.setScaleX(0.88f - j * 0.04f);
                card.setScaleY(0.88f - j * 0.04f);
            }
        }
    }

    private LayoutParams cardLp(int layer) {
        int w = (int) (getWidth() * 0.72f);
        int h = (int) (getHeight() * 0.62f);
        if (w <= 0) w = dp(300);
        if (h <= 0) h = dp(420);
        LayoutParams lp = new LayoutParams(w, h);
        lp.gravity = Gravity.LEFT | Gravity.CENTER_VERTICAL;
        lp.leftMargin = (int) (dp(18) + layer * dp(12));
        return lp;
    }

    private View card(final AppInfo app, final boolean top) {
        FrameLayout card = new FrameLayout(getContext());
        card.setClickable(true);
        card.setCameraDistance(dp(9000));
        card.setPivotX(0f);
        card.setPivotY(getHeight() / 2f);

        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF1C2530, 0xFF0E141A});
        bg.setCornerRadius(dp(22));
        bg.setStroke(dp(1), 0x33FFFFFF);
        card.setBackground(bg);

        LinearLayout content = new LinearLayout(getContext());
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER_HORIZONTAL);
        content.setPadding(dp(18), dp(20), dp(18), dp(18));
        card.addView(content, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        ImageView icon = new ImageView(getContext());
        IconCache.load(getContext(), icon, app.pkg);
        content.addView(icon, new LinearLayout.LayoutParams(dp(76), dp(76)));

        TextView name = new TextView(getContext());
        name.setText(app.label);
        name.setTextColor(Color.WHITE);
        name.setTextSize(18);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        name.setGravity(Gravity.CENTER);
        name.setMaxLines(2);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(-1, -2);
        nlp.topMargin = dp(12);
        content.addView(name, nlp);

        TextView pkg = new TextView(getContext());
        pkg.setText(app.pkg);
        pkg.setTextColor(0x77FFFFFF);
        pkg.setTextSize(10);
        pkg.setGravity(Gravity.CENTER);
        pkg.setMaxLines(1);
        content.addView(pkg, new LinearLayout.LayoutParams(-1, -2));

        // 卡片内容区当作“应用快照”的占位，顶部保留图标与名称，下面是渐变内容区。
        View body = new View(getContext());
        GradientDrawable bodyBg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x2214C8A0, 0x08000000});
        bodyBg.setCornerRadius(dp(14));
        body.setBackground(bodyBg);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-1, 0, 1f);
        blp.topMargin = dp(14);
        content.addView(body, blp);

        TextView hint = new TextView(getContext());
        hint.setText("点击打开 · 向左滑清除");
        hint.setTextColor(0x88FFFFFF);
        hint.setTextSize(10);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(0, dp(10), 0, 0);
        content.addView(hint);

        card.setOnClickListener(v -> host.launch(app.pkg));
        return card;
    }

    private void next() {
        if (index < apps.size() - 1) {
            index++;
            buildStage();
        }
    }

    private void prev() {
        if (index > 0) {
            index--;
            buildStage();
        }
    }

    private void removeCurrent() {
        if (apps.isEmpty()) { host.closeRecents(); return; }
        apps.remove(index);
        if (index >= apps.size()) index = Math.max(0, apps.size() - 1);
        buildStage();
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getX();
                downY = e.getY();
                moved = false;
                return true;
            case MotionEvent.ACTION_MOVE:
                if (Math.abs(e.getX() - downX) > dp(8) || Math.abs(e.getY() - downY) > dp(8)) moved = true;
                return true;
            case MotionEvent.ACTION_UP:
                float dx = e.getX() - downX;
                float dy = e.getY() - downY;
                if (Math.abs(dy) > Math.abs(dx) && dy > dp(56)) next();
                else if (Math.abs(dy) > Math.abs(dx) && dy < -dp(56)) prev();
                else if (dx < -dp(64)) removeCurrent();
                else if (!moved) host.closeRecents();
                return true;
        }
        return super.onTouchEvent(e);
    }

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }
}
