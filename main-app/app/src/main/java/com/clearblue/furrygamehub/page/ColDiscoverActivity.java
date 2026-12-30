package com.clearblue.furrygamehub.page;

import com.clearblue.furrygamehub.L10n;
import com.clearblue.furrygamehub.data.Col;
import com.clearblue.furrygamehub.data.ColPub;
import com.clearblue.furrygamehub.data.When;
import com.clearblue.furrygamehub.ui.Bars;
import com.clearblue.furrygamehub.ui.BounceScrollView;
import com.clearblue.furrygamehub.ui.Palette;
import com.clearblue.furrygamehub.ui.Spin;
import com.clearblue.furrygamehub.ui.Ui;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/**
 * 发现公开合集：把云端所有标成公开的合集列出来，点一条就能读。
 *
 * 以前公开了也只能靠别人知道合集号，这一页就是给「公开」一个去处。
 * 列表来自本机缓存（ColPub），第一次进来要扫一遍各台 broker，所以有转圈。
 */
public class ColDiscoverActivity extends Activity {

    private Palette p;
    private LinearLayout listBox;
    private TextView status;
    private View spin;

    /* 筛选状态：关键字、模式（0 全部 / 1 已订阅 / 2 他人）、标签词 */
    private String query = "";
    private int mode = 0;
    private String tagWord = "";
    private TextView[] chips = new TextView[3];
    private List<Col.One> last = new java.util.ArrayList<Col.One>();
    private boolean lastFromCache = false;
    /** 标签 → 合集 uid 集合（后台算一次，改了关键字才重算）。 */
    private java.util.HashMap<String, java.util.HashSet<String>> tagIdx;
    private String tagIdxWord = null;

    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(com.clearblue.furrygamehub.LocaleHelper.wrap(base));
    }

    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        /* 弹窗里改完数据关掉以后，这一页跟着重画；版本号没变就不动 */
        if (hasFocus) {
            com.clearblue.furrygamehub.data.Rev.touch(this, new Runnable() {
                @Override public void run() { render(com.clearblue.furrygamehub.data.ColPub.cached(ColDiscoverActivity.this), true); }
            });
        }
    }

    private String tr(String zh, String tw, String en) {
        return L10n.tr(this, zh, tw, en);
    }

    public static void open(Activity a) {
        try {
            a.startActivity(new android.content.Intent(a, ColDiscoverActivity.class));
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "ColDiscoverActivity"); }
    }

    @Override protected void onCreate(Bundle st) {
        super.onCreate(st);
        p = Palette.of(this);
        Bars.edgeToEdge(getWindow());
        try { Bars.sync(this); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "ColDiscoverActivity"); }
        setContentView(build());
        com.clearblue.furrygamehub.ui.GlassLayer.attach(this);
        load(false);
    }

    private View build() {
        LinearLayout root = Ui.col(this);
        if (!com.clearblue.furrygamehub.ui.SpringStyle.paintPaper(this, root)) root.setBackgroundColor(p.bg);
        root.setFitsSystemWindows(false);

        LinearLayout head = Ui.row(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 6));
        TextView back = Ui.tv(this, "‹", 26, p.text, true);
        back.setPadding(Ui.dp(this, 6), 0, Ui.dp(this, 10), 0);
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        head.addView(back);
        head.addView(Ui.tv(this, tr("公开合集", "公開合集", "Public lists"), 17, p.text, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView re = Ui.tv(this, tr("重扫", "重掃", "Rescan"), 12.5f, p.primary, true);
        re.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 4), Ui.dp(this, 6));
        re.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { load(true); }
        });
        head.addView(re);
        root.addView(head);

        /* 搜索：名字 / 作者 / 合集号 / 说明，四个字段一起匹配 */
        LinearLayout find = Ui.row(this);
        find.setGravity(Gravity.CENTER_VERTICAL);
        find.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 12), Ui.dp(this, 6));
        final android.widget.EditText box = new android.widget.EditText(this);
        box.setHint(tr("搜名字 / 作者 / 合集号 / 说明", "搜名字 / 作者 / 合集號 / 說明",
                "Search name / author / code / note"));
        box.setTextSize(12.5f);
        box.setSingleLine(true);
        box.setTextColor(p.text);
        box.setHintTextColor(p.textSub);
        box.setBackgroundColor(0x00000000);
        box.setPadding(Ui.dp(this, 10), Ui.dp(this, 7), Ui.dp(this, 10), Ui.dp(this, 7));
        box.setBackground(com.clearblue.furrygamehub.ui.Pages.cardBg(this, p, 10));
        box.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s2, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s2, int a, int b, int c) {}
            @Override public void afterTextChanged(android.text.Editable e) {
                query = e == null ? "" : e.toString().trim();
                apply();
            }
        });
        find.addView(box, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(find);

        LinearLayout bar = Ui.row(this);
        bar.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 12), Ui.dp(this, 2));
        String[] names = new String[]{tr("全部", "全部", "All"), tr("已订阅", "已訂閱", "Subscribed"),
                tr("他人", "他人", "Others")};
        for (int i = 0; i < 3; i++) {
            final int which = i;
            chips[i] = Ui.tv(this, names[i], 11.5f, i == mode ? p.primary : p.textSub, true);
            chips[i].setPadding(Ui.dp(this, 10), Ui.dp(this, 5), Ui.dp(this, 10), Ui.dp(this, 5));
            chips[i].setBackground(com.clearblue.furrygamehub.ui.Pages.fieldBg(this, p, 99f));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = Ui.dp(this, 6);
            chips[i].setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    mode = which;
                    paintChips();
                    apply();
                }
            });
            bar.addView(chips[i], lp);
        }
        root.addView(bar);

        /* 标签筛选：按合集里条目的标签挑合集，标签词由人自己填 */
        LinearLayout tagBar = Ui.row(this);
        tagBar.setGravity(Gravity.CENTER_VERTICAL);
        tagBar.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 12), Ui.dp(this, 4));
        final android.widget.EditText tagBox = new android.widget.EditText(this);
        tagBox.setHint(tr("按标签筛（如 furry、开源、安卓）", "按標籤篩（如 furry、開源、安卓）",
                "Filter by tag (furry, open source…)"));
        tagBox.setTextSize(11.5f);
        tagBox.setSingleLine(true);
        tagBox.setTextColor(p.text);
        tagBox.setHintTextColor(p.textSub);
        tagBox.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 6));
        tagBox.setBackground(com.clearblue.furrygamehub.ui.Pages.cardBg(this, p, 10));
        tagBox.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s2, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s2, int a, int b, int c) {}
            @Override public void afterTextChanged(android.text.Editable e) {
                tagWord = e == null ? "" : e.toString().trim();
                if (tagWord.length() == 0) { apply(); return; }
                buildTagIdx(tagWord);
            }
        });
        tagBar.addView(tagBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(tagBar);

        status = Ui.tv(this, "", 11, p.textSub);
        status.setPadding(Ui.dp(this, 14), 0, Ui.dp(this, 14), Ui.dp(this, 4));
        root.addView(status);

        BounceScrollView sv = new BounceScrollView(this);
        listBox = Ui.col(this);
        listBox.setPadding(Ui.dp(this, 12), Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 20));
        sv.addView(listBox, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return root;
    }

    private void load(boolean force) {
        listBox.removeAllViews();
        status.setText(tr("正在扫云端的公开合集…", "正在掃雲端的公開合集…", "Scanning public lists…"));
        spin = new Spin(this, Spin.colorOf(this, p), 2.2f);
        listBox.addView(spin, new LinearLayout.LayoutParams(Ui.dp(this, 26), Ui.dp(this, 26)));
        ColPub.load(this, force, new ColPub.OnList() {
            @Override public void done(List<Col.One> list, boolean fromCache) {
                /* 扫一轮可能要十几秒，人可能已经退出这一页了 */
                if (isFinishing()) return;
                render(list, fromCache);
            }
        });
    }

    private void paintChips() {
        for (int i = 0; i < chips.length; i++) {
            if (chips[i] == null) continue;
            chips[i].setTextColor(i == mode ? p.primary : p.textSub);
            chips[i].setBackground(com.clearblue.furrygamehub.ui.Pages.fieldBg(this, p, 99f));
        }
    }

    /** 后台把每条合集里的条目标签扫一遍，供标签筛选命中。 */
    private void buildTagIdx(final String word) {
        if (word.equals(tagIdxWord) && tagIdx != null) { apply(); return; }
        status.setText(tr("正在按标签扫合集里的条目…", "正在按標籤掃合集裡的條目…", "Scanning tags…"));
        final List<Col.One> src = new java.util.ArrayList<Col.One>(last);
        new Thread(new Runnable() {
            @Override public void run() {
                final java.util.HashMap<String, java.util.HashSet<String>> map =
                        new java.util.HashMap<String, java.util.HashSet<String>>();
                final java.util.List<String> all = new java.util.ArrayList<String>();
                try {
                    com.clearblue.furrygamehub.data.AppDb db = com.clearblue.furrygamehub.data.DataStore.get(
                            getApplicationContext()).db();
                    for (int i = 0; i < src.size(); i++) {
                        Col.One o = src.get(i);
                        for (int k = 0; k < o.items.size(); k++) {
                            long id;
                            try { id = Long.parseLong(o.items.get(k)); } catch (Throwable t) { continue; }
                            com.clearblue.furrygamehub.data.DataStore.Software sw = db.byId(id);
                            if (sw == null) continue;
                            for (int t = 0; t < sw.tags.size(); t++) {
                                String tag = sw.tags.get(t);
                                java.util.HashSet<String> set = map.get(tag);
                                if (set == null) { set = new java.util.HashSet<String>(); map.put(tag, set); }
                                set.add(o.uid);
                            }
                        }
                    }
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "ColDiscoverActivity"); }
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (isFinishing()) return;
                        tagIdx = map;
                        tagIdxWord = word;
                        apply();
                    }
                });
            }
        }).start();
    }

    private void render(List<Col.One> list, boolean fromCache) {
        last = list == null ? new java.util.ArrayList<Col.One>() : list;
        lastFromCache = fromCache;
        apply();
    }

    private void apply() {
        List<Col.One> list = last;
        boolean fromCache = lastFromCache;
        listBox.removeAllViews();
        final String me = com.clearblue.furrygamehub.data.ProfileStore.id(this);
        int shown = 0;
        java.util.HashSet<String> tagHit = null;
        if (tagWord.length() > 0 && tagIdx != null) {
            tagHit = new java.util.HashSet<String>();
            for (java.util.Map.Entry<String, java.util.HashSet<String>> en : tagIdx.entrySet()) {
                if (en.getKey() == null) continue;
                if (en.getKey().toLowerCase(java.util.Locale.ROOT).contains(tagWord.toLowerCase(java.util.Locale.ROOT))) {
                    tagHit.addAll(en.getValue());
                }
            }
        }
        for (int i = 0; i < list.size(); i++) {
            final Col.One o = list.get(i);
            if (o.uid.length() == 0) continue;
            if (mode == 1 && !com.clearblue.furrygamehub.data.ColSub.has(this, o.uid)) continue;
            if (mode == 2 && me != null && me.equals(o.own)) continue;
            if (tagHit != null && !tagHit.contains(o.uid)) continue;
            if (query.length() > 0) {
                String q = query.toLowerCase(java.util.Locale.ROOT);
                String hay = (o.name + " " + o.own + " " + o.uid + " " + o.note).toLowerCase(java.util.Locale.ROOT);
                if (!hay.contains(q)) continue;
            }
            shown++;
            LinearLayout card = Ui.col(this);
            card.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
            card.setBackground(com.clearblue.furrygamehub.ui.Pages.cardBg(this, p, 12));
            LinearLayout top = Ui.row(this);
            top.setGravity(Gravity.CENTER_VERTICAL);
            top.addView(Ui.tv(this, o.name.length() == 0 ? tr("未命名", "未命名", "Untitled") : o.name,
                    13.5f, p.text, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            top.addView(Ui.tv(this, o.items.size() + tr(" 条", " 條", " items"), 11, p.textSub));
            /* 订阅过又有改动：在这一条上直接标出来 */
            boolean upd = false;
            for (com.clearblue.furrygamehub.data.ColSub.Sub su
                    : com.clearblue.furrygamehub.data.ColSub.list(this)) {
                if (su.uid.equals(o.uid) && su.newer) { upd = true; break; }
            }
            if (upd) {
                TextView up = Ui.tv(this, tr("有更新", "有更新", "Updated"), 10.5f, p.primary, true);
                up.setPadding(Ui.dp(this, 6), 0, 0, 0);
                top.addView(up);
            }
            /* 订阅：点一下关注，这个合集有新改动时会在这一页和个人页提示 */
            final boolean mine = me != null && me.equals(o.own);
            if (!mine) {
                final boolean subbed = com.clearblue.furrygamehub.data.ColSub.has(this, o.uid);
                final TextView sub = Ui.tv(this, subbed ? tr("已订阅", "已訂閱", "Subscribed")
                        : tr("＋ 订阅", "＋ 訂閱", "＋ Subscribe"), 11.5f,
                        subbed ? p.primary : p.textSub, true);
                sub.setPadding(Ui.dp(this, 8), Ui.dp(this, 2), 0, Ui.dp(this, 2));
                final String nm = o.name;
                final long at = o.at;
                sub.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        if (com.clearblue.furrygamehub.data.ColSub.has(ColDiscoverActivity.this, o.uid)) {
                            com.clearblue.furrygamehub.data.ColSub.remove(ColDiscoverActivity.this, o.uid);
                            sub.setText(tr("＋ 订阅", "＋ 訂閱", "＋ Subscribe"));
                            sub.setTextColor(p.textSub);
                        } else {
                            com.clearblue.furrygamehub.data.ColSub.toggle(ColDiscoverActivity.this, o.uid, nm, at);
                            sub.setText(tr("已订阅", "已訂閱", "Subscribed"));
                            sub.setTextColor(p.primary);
                        }
                    }
                });
                top.addView(sub);
            }
            card.addView(top);
            String who = me != null && me.equals(o.own) ? tr("我的", "我的", "Mine")
                    : (o.own.length() == 0 ? tr("作者未知", "作者未知", "Unknown author") : tr("作者 ", "作者 ", "by ") + o.own);
            card.addView(Ui.tv(this, who + " · " + When.stamp(o.at), 11, p.textSub));
            if (o.note.length() > 0) card.addView(Ui.tv(this, o.note, 12, p.textSub));
            Ui.clickable(this, card, p, 12);
            card.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { ColActivity.openCode(ColDiscoverActivity.this, o.uid); }
            });
            listBox.addView(card);
            listBox.addView(Ui.spacer(this, 8));
        }
        if (shown == 0) {
            boolean filtering = query.length() > 0 || tagWord.length() > 0 || mode != 0;
            status.setText(filtering
                    ? tr("没有符合条件的合集，换个词或点「全部」", "沒有符合條件的合集，換個詞或點「全部」",
                    "Nothing matches; try another word or All")
                    : tr("现在还没有人公开合集。自己公开一条就会出现。",
                    "現在還沒有人公開合集。自己公開一條就會出現。",
                    "Nobody has published a list yet."));
        } else {
            status.setText(fromCache
                    ? tr("显示的是本机缓存，点右上「重扫」拉最新的", "顯示的是本機快取，點右上「重掃」拉最新的",
                    "From local cache; tap Rescan for the latest")
                    : tr("共 " + shown + " 条公开合集", "共 " + shown + " 條公開合集", shown + " public lists"));
        }
    }

    @Override public void onConfigurationChanged(android.content.res.Configuration nc) {
        super.onConfigurationChanged(nc);
        /* 清单里声明了 configChanges，系统不会重建；不重建的话横屏后还是竖屏那套宽度，
           内容被拉扁、搜索框被挤。这里主动按新窗口重算一次。 */
        Ui.rebuildOnConfigChange(this);
    }
}
