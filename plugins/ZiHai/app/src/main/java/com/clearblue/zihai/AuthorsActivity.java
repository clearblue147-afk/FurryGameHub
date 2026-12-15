package com.clearblue.zihai;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** 作家总目：按作品数排，点一位作家进入他一个人的全集。 */
public class AuthorsActivity extends Activity {
    private Palette p;
    private ListView list;
    private SearchEditText search;
    private TextView countLine, empty, loading;
    private Adapter adapter;
    private final List<AuthorInfo> all = new ArrayList<>();
    private final List<Object> rows = new ArrayList<>();
    private String query = "";

    static final class AuthorInfo {
        String name, bio, dynasty;
        int count;
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        
        SpringStyle.install(this);
L10n.init(this);
        L10n.init(this);
        p = Palette.of(this);
        getWindow().setStatusBarColor(p.bg);
        getWindow().setNavigationBarColor(p.bg);
        if (!p.dark) getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        build();
        load();
    }

    private void build() {
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(p.bg);

        FrameLayout hero = new FrameLayout(this);
        hero.setBackground(Ui.gradient(this, new int[]{p.dark ? 0xFF08221B : 0xFF0B3D30,
                p.dark ? 0xFF0F3B2E : 0xFF146B51}, 0));
        LinearLayout top = Ui.row(this);
        top.setPadding(Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 4));
        TextView back = Ui.text(this, "‹", 27, Color.WHITE, true);
        back.setGravity(Gravity.CENTER);
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        top.addView(back, new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44)));
        TextView kicker = Ui.text(this, "A U T H O R   I N D E X", 9.5f, 0xCCE5FFF6, true);
        kicker.setLetterSpacing(0.18f);
        top.addView(kicker, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView lang = Ui.textFont(this, L10n.label(), 10, 0xEEFFFFFF, Fonts.UI, true);
        lang.setGravity(Gravity.CENTER);
        lang.setPadding(Ui.dp(this, 9), Ui.dp(this, 5), Ui.dp(this, 9), Ui.dp(this, 5));
        lang.setBackground(Ui.stroke(this, 0x22FFFFFF, 10, 0x55FFFFFF, 1));
        lang.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { L10n.set(AuthorsActivity.this, L10n.next()); recreate(); }
        });
        LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ll.rightMargin = Ui.dp(this, 8);
        top.addView(lang, ll);
        TextView mark = Ui.text(this, L10n.tr("合集", "合集", "COLLECTIONS"), 9.5f, 0xCCFFFFFF, true);
        top.addView(mark);
        hero.addView(top, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView ghost = Ui.glyph(this, "集", 122f, 0x1FFFFFFF);
        ghost.setRotation(-7f);
        FrameLayout.LayoutParams glp = new FrameLayout.LayoutParams(Ui.dp(this, 150), Ui.dp(this, 150));
        glp.gravity = Gravity.RIGHT | Gravity.BOTTOM;
        glp.rightMargin = Ui.dp(this, -6); glp.bottomMargin = Ui.dp(this, -26);
        hero.addView(ghost, glp);
        LinearLayout hb = Ui.col(this);
        hb.setPadding(Ui.dp(this, 20), Ui.dp(this, 22), Ui.dp(this, 20), Ui.dp(this, 18));
        hb.addView(Ui.text(this, L10n.tr("作 家 合 集", "作 家 合 集", "AUTHOR COLLECTIONS"), 27, Color.WHITE, true));
        TextView sub = Ui.text(this, L10n.tr("一位作家一页，作品不散开", "一位作家一頁，作品不散開",
                "One page for every writer; works stay together"), 11.5f, 0xDDE8FFF8, false);
        sub.setPadding(0, Ui.dp(this, 4), 0, 0);
        hb.addView(sub);
        hero.addView(hb);
        root.addView(hero, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 172)));

        FrameLayout deck = new FrameLayout(this);
        deck.setBackground(Ui.stroke(this, p.paper, 16, p.line, 1));
        deck.setElevation(Ui.dp(this, 4));
        LinearLayout dr = Ui.row(this);
        dr.setPadding(Ui.dp(this, 12), Ui.dp(this, 5), Ui.dp(this, 6), Ui.dp(this, 5));
        TextView lens = Ui.text(this, "⌕", 21, p.primaryDeep, true);
        lens.setGravity(Gravity.CENTER);
        dr.addView(lens, new LinearLayout.LayoutParams(Ui.dp(this, 28), Ui.dp(this, 38)));
        search = new SearchEditText(this);
        search.setSingleLine(true);
        search.setTextSize(14);
        search.setTextColor(p.ink);
        search.setHintTextColor(p.sub);
        search.setHint(L10n.tr("查作家名", "查作家名", "Find an author"));
        search.setBackground(null);
        search.setPadding(Ui.dp(this, 3), 0, Ui.dp(this, 3), 0);
        search.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        MainActivity.SearchBox.fix(this, search);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int c, int d) {}
            @Override public void onTextChanged(CharSequence s, int a, int c, int d) {}
            @Override public void afterTextChanged(Editable s) {
                query = s == null ? "" : s.toString().trim();
                apply();
            }
        });
        dr.addView(search, new LinearLayout.LayoutParams(0, Ui.dp(this, 38), 1f));
        deck.addView(dr, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.leftMargin = Ui.dp(this, 16); dlp.rightMargin = Ui.dp(this, 16); dlp.topMargin = Ui.dp(this, -18);
        root.addView(deck, dlp);

        LinearLayout head = Ui.row(this);
        head.setPadding(Ui.dp(this, 18), Ui.dp(this, 12), Ui.dp(this, 18), Ui.dp(this, 6));
        head.addView(Ui.text(this, L10n.tr("作 家 总 目", "作 家 總 目", "AUTHOR INDEX"), 10, p.primaryDeep, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        countLine = Ui.text(this, "", 10.5f, p.sub, false);
        head.addView(countLine);
        root.addView(head);

        FrameLayout area = new FrameLayout(this);
        list = new ListView(this);
        list.setDivider(null); list.setDividerHeight(0);
        list.setVerticalScrollBarEnabled(false);
        list.setClipToPadding(false);
        list.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 12), Ui.dp(this, 12));
        adapter = new Adapter();
        list.setAdapter(adapter);
        area.addView(list, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        loading = Ui.text(this, L10n.tr("正在整理作家总目", "正在整理作家總目", "Building the author index"), 13, p.sub, false);
        loading.setGravity(Gravity.CENTER);
        area.addView(loading, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        empty = Ui.text(this, L10n.tr("没有这个作家。", "沒有這個作家。", "No such author."), 13, p.sub, false);
        empty.setGravity(Gravity.CENTER);
        empty.setVisibility(View.GONE);
        area.addView(empty, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(area, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
    }

    private void load() {
        new Thread(new Runnable() {
            @Override public void run() {
                HanziStore.Data d = HanziStore.load(AuthorsActivity.this);
                List<AuthorInfo> out = new ArrayList<>();
                for (java.util.Map.Entry<String, List<Entry>> en : d.authors.entrySet()) {
                    AuthorInfo a = new AuthorInfo();
                    a.name = en.getKey();
                    a.count = en.getValue().size();
                    a.bio = d.bios.get(a.name);
                    a.dynasty = d.authorDynasty.get(a.name);
                    out.add(a);
                }
                Collections.sort(out, new Comparator<AuthorInfo>() {
                    @Override public int compare(AuthorInfo a, AuthorInfo b) {
                        int da = dynastyRank(a.dynasty), db = dynastyRank(b.dynasty);
                        if (da != db) return da - db;
                        if (a.count != b.count) return b.count - a.count;
                        return a.name.compareTo(b.name);
                    }
                });
                final List<AuthorInfo> f = out;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        all.clear(); all.addAll(f);
                        loading.setVisibility(View.GONE);
                        countLine.setText(L10n.tr(all.size() + " 位作家 · 按朝代分组",
                                all.size() + " 位作家 · 按朝代分組",
                                all.size() + " authors · grouped by dynasty"));
                        apply();
                    }
                });
            }
        }, "zihai-authors").start();
    }

    private void apply() {
        rows.clear();
        String last = null;
        for (AuthorInfo a : all) {
            if (query.length() > 0 && !a.name.contains(query)
                    && (a.dynasty == null || !dynastyLabel(a.dynasty).toLowerCase().contains(query.toLowerCase()))) continue;
            String d = dynastyLabel(a.dynasty);
            if (!d.equals(last)) { rows.add(d); last = d; }
            rows.add(a);
        }
        adapter.notifyDataSetChanged();
        empty.setVisibility(rows.isEmpty() && all.size() > 0 ? View.VISIBLE : View.GONE);
    }

    static int dynastyRank(String d) {
        String k = d == null ? "" : d;
        String[] order = {"先秦", "秦", "汉", "汉末", "三国", "魏晋", "晋", "南北朝", "隋", "唐", "五代", "宋", "辽", "金", "元", "明", "清", "近现代", "当代", ""};
        for (int i = 0; i < order.length; i++) {
            if (order[i].length() == 0) continue;
            if (k.startsWith(order[i])) return i;
        }
        return order.length - 1;
    }

    static String dynastyLabel(String d) {
        if (d == null || d.length() == 0) return L10n.tr("朝代未详", "朝代未詳", "Dynasty unknown");
        if (d.startsWith("先秦")) return L10n.tr("先秦", "先秦", "Pre-Qin");
        if (d.startsWith("汉")) return L10n.tr("汉", "漢", "Han");
        if (d.startsWith("三国")) return L10n.tr("三国", "三國", "Three Kingdoms");
        if (d.startsWith("魏晋") || d.startsWith("晋")) return L10n.tr("魏晋", "魏晉", "Wei–Jin");
        if (d.startsWith("南北朝")) return L10n.tr("南北朝", "南北朝", "Northern & Southern");
        if (d.startsWith("隋")) return L10n.tr("隋", "隋", "Sui");
        if (d.startsWith("唐")) return L10n.tr("唐", "唐", "Tang");
        if (d.startsWith("五代")) return L10n.tr("五代", "五代", "Five Dynasties");
        if (d.startsWith("宋")) return L10n.tr("宋", "宋", "Song");
        if (d.startsWith("辽")) return L10n.tr("辽", "遼", "Liao");
        if (d.startsWith("金")) return L10n.tr("金", "金", "Jin");
        if (d.startsWith("元")) return L10n.tr("元", "元", "Yuan");
        if (d.startsWith("明")) return L10n.tr("明", "明", "Ming");
        if (d.startsWith("清")) return L10n.tr("清", "清", "Qing");
        if (d.contains("现代") || d.contains("当代")) return L10n.tr("近现代", "近現代", "Modern");
        return d;
    }

    private class Adapter extends BaseAdapter {
        @Override public int getCount() { return rows.size(); }
        @Override public Object getItem(int i) { return rows.get(i); }
        @Override public long getItemId(int i) { return i; }
        @Override public int getViewTypeCount() { return 2; }
        @Override public int getItemViewType(int i) { return rows.get(i) instanceof String ? 0 : 1; }

        @Override public View getView(int pos, View cv, ViewGroup parent) {
            Object item = rows.get(pos);
            if (item instanceof String) {
                LinearLayout head = Ui.col(AuthorsActivity.this);
                head.setPadding(Ui.dp(AuthorsActivity.this, 8), Ui.dp(AuthorsActivity.this, 16),
                        Ui.dp(AuthorsActivity.this, 8), Ui.dp(AuthorsActivity.this, 5));
                LinearLayout line = Ui.row(AuthorsActivity.this);
                TextView title = Ui.textFont(AuthorsActivity.this, (String) item, 13,
                        p.primaryDeep, Fonts.POETRY, true);
                line.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                TextView mark = Ui.textFont(AuthorsActivity.this, "DYNASTY", 8.5f, p.sub, Fonts.META, false);
                mark.setLetterSpacing(0.18f);
                line.addView(mark);
                head.addView(line);
                View rule = new View(AuthorsActivity.this);
                rule.setBackgroundColor(p.primary);
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(Ui.dp(AuthorsActivity.this, 38), Ui.dp(AuthorsActivity.this, 2));
                rlp.topMargin = Ui.dp(AuthorsActivity.this, 5);
                head.addView(rule, rlp);
                return head;
            }
            Holder h;
            if (cv == null) {
                h = new Holder();
                LinearLayout row = Ui.row(AuthorsActivity.this);
                row.setPadding(Ui.dp(AuthorsActivity.this, 8), Ui.dp(AuthorsActivity.this, 8),
                        Ui.dp(AuthorsActivity.this, 8), Ui.dp(AuthorsActivity.this, 8));
                row.setBackgroundColor(pos % 2 == 0 ? p.paper : p.paperAlt);
                TextView seal = Ui.textFont(AuthorsActivity.this, "", 17f, p.onPrimary, Fonts.HANZI, false);
                seal.setGravity(Gravity.CENTER);
                seal.setBackground(Ui.bg(AuthorsActivity.this, p.primary, 22));
                row.addView(seal, new LinearLayout.LayoutParams(Ui.dp(AuthorsActivity.this, 42), Ui.dp(AuthorsActivity.this, 42)));
                h.seal = seal;
                LinearLayout col = Ui.col(AuthorsActivity.this);
                col.setPadding(Ui.dp(AuthorsActivity.this, 12), 0, Ui.dp(AuthorsActivity.this, 4), 0);
                h.name = Ui.textFont(AuthorsActivity.this, "", 15, p.ink, Fonts.POETRY, true);
                col.addView(h.name);
                h.meta = Ui.textFont(AuthorsActivity.this, "", 10.5f, p.sub, Fonts.META, false);
                h.meta.setPadding(0, Ui.dp(AuthorsActivity.this, 3), 0, 0);
                col.addView(h.meta);
                row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                TextView arrow = Ui.textFont(AuthorsActivity.this, "›", 20, p.primary, Fonts.UI, true);
                arrow.setGravity(Gravity.CENTER);
                row.addView(arrow, new LinearLayout.LayoutParams(Ui.dp(AuthorsActivity.this, 24), Ui.dp(AuthorsActivity.this, 42)));
                cv = row;
            } else h = (Holder) cv.getTag();
            AuthorInfo a = (AuthorInfo) item;
            h.seal.setText(a.name.length() == 0 ? "?" : a.name.substring(0, 1));
            h.name.setText(a.name);
            String m = dynastyLabel(a.dynasty) + "  ·  "
                    + L10n.tr(a.count + " 篇", a.count + " 篇", a.count + " works");
            if (a.bio != null && a.bio.length() > 0) m += "  ·  " + L10n.tr("有小传", "有小傳", "with bio");
            h.meta.setText(m);
            final String author = a.name;
            cv.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Intent i = new Intent(AuthorsActivity.this, AuthorActivity.class);
                    i.putExtra("author", author);
                    startActivity(i);
                }
            });
            cv.setTag(h);
            cv.setAlpha(0f); cv.setTranslationX(Ui.dp(AuthorsActivity.this, 12));
            cv.animate().alpha(1f).translationX(0f).setDuration(190L + (pos % 5) * 22L).start();
            return cv;
        }
    }

    private static final class Holder { TextView seal, name, meta; }
}
