package com.clearblue.furrygamehub;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** 链接体检页：所有入口按状态排序，失效项可直接跳回原详情页。 */
public class LinkHealthActivity extends Activity {
    private static final String FILTER_ALL = "all";
    private static final String FILTER_BAD = "bad";
    private static final String FILTER_BLOCKED = "blocked";
    private static final String FILTER_OK = "ok";

    private Palette p;
    private LayoutCfg cfg;
    private FrameLayout root;
    private LinearLayout list;
    private LinearLayout head;
    private String filter = FILTER_BAD;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean ticking;

    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(LocaleHelper.wrap(base));
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        p = Palette.of(this);
        cfg = LayoutCfg.compute(this);
        Ui.setScale(cfg.textScale * LocaleHelper.fontFactor(this));
        build();
        handler.postDelayed(new Runnable() {
            @Override public void run() {
                List<LinkHealth.Target> all = LinkHealth.targets(LinkHealthActivity.this);
                LinkHealth.start(LinkHealthActivity.this, all, false);
                tick();
            }
        }, 500);
    }

    @Override protected void onResume() {
        super.onResume();
        if (list != null) fill();
        tick();
    }

    @Override protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private void build() {
        root = new FrameLayout(this);
        root.setBackgroundColor(p.bg);
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.setClipToPadding(false);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, Math.max(16, cfg.pad));
        col.setPadding(pad + SystemBars.left(), Ui.dp(this, 14) + SystemBars.top(),
                pad + SystemBars.right(), Ui.dp(this, 26) + SystemBars.bottom());
        sv.addView(col, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(sv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = Ui.tv(this, "‹", 30, p.text, true);
        back.setGravity(Gravity.CENTER);
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        top.addView(back, new LinearLayout.LayoutParams(Ui.dp(this, 38), Ui.dp(this, 44)));
        TextView title = Ui.tv(this, L10n.tr(this, "链接体检", "連結體檢", "Link check"), 23, p.text, true);
        top.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView run = Ui.tv(this, L10n.tr(this, "重新检测", "重新檢測", "Recheck"), 13, p.onPrimary, true);
        run.setGravity(Gravity.CENTER);
        run.setPadding(Ui.dp(this, 13), Ui.dp(this, 8), Ui.dp(this, 13), Ui.dp(this, 8));
        run.setBackground(Ui.bg(this, p.primary, 18));
        run.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (LinkHealth.isRunning()) {
                    Toast.makeText(LinkHealthActivity.this, L10n.tr(LinkHealthActivity.this,
                            "检测正在进行", "檢測正在進行", "Check already running"), Toast.LENGTH_SHORT).show();
                    return;
                }
                LinkHealth.start(LinkHealthActivity.this, LinkHealth.targets(LinkHealthActivity.this), true);
                tick();
            }
        });
        top.addView(run);
        col.addView(top);

        TextView intro = Ui.tv(this, L10n.tr(this,
                "打开软件后会在后台自动补查过期链接，不影响正常浏览。这里可以看全部入口、失效项和受限项，点一条回到对应详情页。",
                "開啟軟體後會在背景自動補查過期連結，不影響正常瀏覽。這裡可以看全部入口、失效項和受限項，點一條回到對應詳情頁。",
                "Stale links are checked in the background after launch without blocking browsing. Review all, dead and restricted links here; tap one to open its detail page."),
                12, p.textSub);
        intro.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 12));
        col.addView(intro);

        head = new LinearLayout(this);
        head.setOrientation(LinearLayout.VERTICAL);
        col.addView(head);

        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        col.addView(list);
        setContentView(root);
        fill();
    }

    private void tick() {
        if (ticking) return;
        ticking = true;
        handler.postDelayed(new Runnable() {
            @Override public void run() {
                ticking = false;
                if (isFinishing()) return;
                fill();
                if (LinkHealth.isRunning()) tick();
            }
        }, 1000);
    }

    private void fill() {
        if (head == null || list == null) return;
        head.removeAllViews();
        list.removeAllViews();

        int bad = LinkHealth.deadCount(this);
        int checked = LinkHealth.checkedCount(this);
        int total = LinkHealth.targets(this).size();
        TextView summary = Ui.tv(this, L10n.tr(this, "已查 ", "已查 ", "Checked ") + checked + " / " + total
                + L10n.tr(this, "，失效 ", "，失效 ", ", dead ") + bad,
                13, bad > 0 ? 0xFFC43B2E : p.textSub, true);
        head.addView(summary);
        if (LinkHealth.isRunning()) {
            TextView prog = Ui.tv(this, L10n.tr(this, "正在检测 ", "正在檢測 ", "Checking ")
                    + LinkHealth.progressDone() + " / " + LinkHealth.progressTotal(), 11.5f, p.textSub);
            prog.setPadding(0, Ui.dp(this, 4), 0, 0);
            head.addView(prog);
        }
        LinearLayout chips = new LinearLayout(this);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        chips.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 12));
        addChip(chips, FILTER_BAD, L10n.tr(this, "失效", "失效", "Dead"), bad);
        addChip(chips, FILTER_ALL, L10n.tr(this, "全部", "全部", "All"), total);
        addChip(chips, FILTER_BLOCKED, L10n.tr(this, "受限", "受限", "Restricted"), count(LinkHealth.BLOCKED));
        addChip(chips, FILTER_OK, L10n.tr(this, "正常", "正常", "OK"), count(LinkHealth.OK));
        head.addView(chips);

        List<LinkHealth.Target> all = LinkHealth.targets(this);
        Map<String, LinkHealth.Result> rs = LinkHealth.results(this);
        List<Row> rows = new ArrayList<Row>();
        java.util.HashSet<String> seen = new java.util.HashSet<String>();
        for (LinkHealth.Target t : all) {
            if (t.url == null || !seen.add(t.url)) continue;
            LinkHealth.Result r = rs.get(t.url);
            String st = r == null ? LinkHealth.UNKNOWN : r.status;
            if (!matches(st)) continue;
            Row row = new Row();
            row.target = t;
            row.result = r;
            rows.add(row);
        }
        Collections.sort(rows, new Comparator<Row>() {
            @Override public int compare(Row a, Row b) {
                int ra = rank(a.result == null ? LinkHealth.UNKNOWN : a.result.status);
                int rb = rank(b.result == null ? LinkHealth.UNKNOWN : b.result.status);
                if (ra != rb) return ra - rb;
                return a.target.title.compareToIgnoreCase(b.target.title);
            }
        });
        if (rows.isEmpty()) {
            list.addView(note(L10n.tr(this, "这个分类暂时没有条目。", "這個分類暫時沒有條目。", "No items in this filter.")));
            return;
        }
        for (Row row : rows) list.addView(rowView(row));
    }

    private boolean matches(String status) {
        if (FILTER_ALL.equals(filter)) return true;
        if (FILTER_BAD.equals(filter)) return LinkHealth.isBad(status);
        if (FILTER_BLOCKED.equals(filter)) return LinkHealth.BLOCKED.equals(status);
        if (FILTER_OK.equals(filter)) return LinkHealth.OK.equals(status);
        return true;
    }

    private int rank(String status) {
        if (LinkHealth.isBad(status)) return 0;
        if (LinkHealth.BLOCKED.equals(status)) return 1;
        if (LinkHealth.UNKNOWN.equals(status)) return 2;
        return 3;
    }

    private int count(String status) {
        int n = 0;
        for (LinkHealth.Result r : LinkHealth.results(this).values()) if (status.equals(r.status)) n++;
        return n;
    }

    private void addChip(LinearLayout row, final String key, String text, int n) {
        boolean on = key.equals(filter);
        TextView chip = Ui.tv(this, text + " " + n, 12.5f, on ? p.onPrimary : p.text, on);
        chip.setGravity(Gravity.CENTER);
        chip.setPadding(Ui.dp(this, 12), Ui.dp(this, 7), Ui.dp(this, 12), Ui.dp(this, 7));
        chip.setBackground(Ui.bg(this, on ? p.primary : p.chipBg, 17));
        chip.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { filter = key; fill(); }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = Ui.dp(this, 8);
        row.addView(chip, lp);
    }

    private TextView note(String s) {
        TextView t = Ui.tv(this, s, 13, p.textSub);
        t.setPadding(Ui.dp(this, 4), Ui.dp(this, 18), Ui.dp(this, 4), Ui.dp(this, 18));
        return t;
    }

    private View rowView(final Row row) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        box.setBackground(Ui.bg(this, p.surface, 13));

        LinearLayout titleLine = new LinearLayout(this);
        titleLine.setGravity(Gravity.CENTER_VERTICAL);
        titleLine.setPadding(Ui.dp(this, 23), 0, 0, 0);
        TextView title = Ui.tv(this, row.target.title, 13.5f, p.text, true);
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        titleLine.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView section = Ui.tv(this, row.target.section, 10.5f, p.textSub);
        section.setSingleLine(true);
        section.setPadding(Ui.dp(this, 7), 0, 0, 0);
        titleLine.addView(section, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        box.addView(titleLine);

        LinearLayout urlLine = new LinearLayout(this);
        urlLine.setGravity(Gravity.CENTER_VERTICAL);
        ImageView icon = new ImageView(this);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int ic = LinkHealth.iconFor(this, row.target);
        if (ic != 0) icon.setImageResource(ic);
        urlLine.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 15), Ui.dp(this, 15)));
        TextView url = Ui.tv(this, row.target.url, 11, p.textSub);
        url.setSingleLine(true);
        url.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        url.setPadding(Ui.dp(this, 8), 0, 0, 0);
        urlLine.addView(url, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView st = Ui.tv(this, LinkHealth.statusLabel(this,
                row.result == null ? LinkHealth.UNKNOWN : row.result.status), 10.5f,
                badgeColor(row.result == null ? LinkHealth.UNKNOWN : row.result.status), true);
        st.setPadding(Ui.dp(this, 7), 0, 0, 0);
        urlLine.addView(st);
        LinearLayout.LayoutParams ulp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        ulp.topMargin = Ui.dp(this, 4);
        box.addView(urlLine, ulp);

        if (row.result != null && row.result.message != null && row.result.message.length() > 0
                && LinkHealth.isBad(row.result.status)) {
            TextView why = Ui.tv(this, row.result.message, 10, p.textSub);
            why.setPadding(Ui.dp(this, 23), Ui.dp(this, 3), 0, 0);
            why.setSingleLine(true);
            why.setEllipsize(android.text.TextUtils.TruncateAt.END);
            box.addView(why);
        }

        box.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                LinkHealth.Target t = row.target;
                if (t.detailType != null && t.detailType.length() > 0 && t.detailIndex >= 0) {
                    DetailActivity.open(LinkHealthActivity.this, t.detailType, t.detailIndex, t.title);
                } else if (t.detailType != null && t.detailType.length() > 0) {
                    DetailActivity.open(LinkHealthActivity.this, t.detailType, t.detailIndex, t.title);
                }
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(this, 7);
        box.setLayoutParams(lp);
        return box;
    }

    private int badgeColor(String status) {
        if (LinkHealth.isBad(status)) return 0xFFC43B2E;
        if (LinkHealth.BLOCKED.equals(status)) return 0xFF9A6A00;
        if (LinkHealth.OK.equals(status)) return 0xFF217A4B;
        return p.textSub;
    }

    private static class Row {
        LinkHealth.Target target;
        LinkHealth.Result result;
    }
}
