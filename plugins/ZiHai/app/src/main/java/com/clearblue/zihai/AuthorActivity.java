package com.clearblue.zihai;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** 单个作家的合集页：他的所有作品集中在这一页，不会散到别处。 */
public class AuthorActivity extends Activity {
    private Palette p;
    private String author;
    private ListView list;
    private TextView countLine, loading, empty, bioView;
    private Adapter adapter;
    private final List<Entry> works = new ArrayList<>();

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        
        SpringStyle.install(this);
L10n.init(this);
        p = Palette.of(this);
        author = getIntent().getStringExtra("author");
        if (author == null) author = "";
        getWindow().setStatusBarColor(p.dark ? 0xFF08221B : 0xFF0B3D30);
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
        top.setPadding(Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 2));
        TextView back = Ui.text(this, "‹", 27, Color.WHITE, true);
        back.setGravity(Gravity.CENTER);
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        top.addView(back, new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44)));
        TextView kicker = Ui.text(this, "W R I T E R   ·   C O L L E C T E D", 9f, 0xCCE5FFF6, true);
        kicker.setLetterSpacing(0.16f);
        top.addView(kicker, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView lang = Ui.textFont(this, L10n.label(), 10, 0xEEFFFFFF, Fonts.UI, true);
        lang.setGravity(Gravity.CENTER);
        lang.setPadding(Ui.dp(this, 9), Ui.dp(this, 5), Ui.dp(this, 9), Ui.dp(this, 5));
        lang.setBackground(Ui.stroke(this, 0x22FFFFFF, 10, 0x55FFFFFF, 1));
        lang.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { L10n.set(AuthorActivity.this, L10n.next()); recreate(); }
        });
        top.addView(lang);
        hero.addView(top, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView ghost = Ui.glyph(this, author.length() == 0 ? "集" : author.substring(0, 1),
                118f, 0x1AFFFFFF);
        ghost.setRotation(-6f);
        FrameLayout.LayoutParams glp = new FrameLayout.LayoutParams(Ui.dp(this, 150), Ui.dp(this, 150));
        glp.gravity = Gravity.RIGHT | Gravity.BOTTOM;
        glp.rightMargin = Ui.dp(this, 0); glp.bottomMargin = Ui.dp(this, -28);
        hero.addView(ghost, glp);

        LinearLayout hb = Ui.col(this);
        hb.setPadding(Ui.dp(this, 20), Ui.dp(this, 12), Ui.dp(this, 20), Ui.dp(this, 16));
        TextView name = Ui.text(this, author, author.length() > 12 ? 22f : 28f, Color.WHITE, true);
        name.setMaxLines(2);
        name.setEllipsize(TextUtils.TruncateAt.END);
        hb.addView(name);
        countLine = Ui.text(this, "", 11, 0xDDE8FFF8, false);
        countLine.setPadding(0, Ui.dp(this, 4), 0, 0);
        hb.addView(countLine);
        bioView = Ui.text(this, "", 10.5f, 0xCCE8FFF8, false);
        bioView.setMaxLines(7);
        bioView.setLineSpacing(Ui.dp(this, 3), 1f);
        bioView.setPadding(0, Ui.dp(this, 6), 0, 0);
        hb.addView(bioView);
        hero.addView(hb);
        root.addView(hero, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 226)));

        LinearLayout head = Ui.row(this);
        head.setPadding(Ui.dp(this, 18), Ui.dp(this, 14), Ui.dp(this, 18), Ui.dp(this, 6));
        head.addView(Ui.text(this, L10n.tr("全 部 作 品", "全 部 作 品", "ALL WORKS"), 10, p.primaryDeep, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView mark = Ui.text(this, L10n.tr("按篇名排", "按篇名排", "by title"), 10, p.sub, false);
        head.addView(mark);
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
        loading = Ui.text(this, L10n.tr("正在展开这一家的全集", "正在展開這一家的全集", "Opening this collection"), 13, p.sub, false);
        loading.setGravity(Gravity.CENTER);
        area.addView(loading, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        empty = Ui.text(this, L10n.tr("没有找到作品。", "沒有找到作品。", "No works found."), 13, p.sub, false);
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
                HanziStore.Data d = HanziStore.load(AuthorActivity.this);
                List<Entry> src = d.authors.get(author);
                final List<Entry> out = new ArrayList<>();
                if (src != null) {
                    out.addAll(src);
                    Collections.sort(out, new Comparator<Entry>() {
                        @Override public int compare(Entry a, Entry b) {
                            int c = a.text.compareTo(b.text);
                            return c != 0 ? c : a.source.compareTo(b.source);
                        }
                    });
                }
                final String bio = d.bios.get(author);
                final String dyn = d.authorDynasty.get(author);
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        works.clear(); works.addAll(out);
                        loading.setVisibility(View.GONE);
                        countLine.setText((dyn == null || dyn.length() == 0 ? "" : dyn + " · ")
                                + L10n.tr(works.size() + " 篇作品", works.size() + " 篇作品",
                                works.size() + " works"));
                        bioView.setText(bio == null ? "" : bio);
                        bioView.setVisibility(bio == null || bio.length() == 0 ? View.GONE : View.VISIBLE);
                        adapter.notifyDataSetChanged();
                        empty.setVisibility(works.isEmpty() ? View.VISIBLE : View.GONE);
                    }
                });
            }
        }, "zihai-author").start();
    }

    private class Adapter extends BaseAdapter {
        @Override public int getCount() { return works.size(); }
        @Override public Object getItem(int i) { return works.get(i); }
        @Override public long getItemId(int i) { return i; }
        @Override public View getView(int pos, View cv, ViewGroup parent) {
            Holder h;
            if (cv == null) {
                h = new Holder();
                LinearLayout row = Ui.row(AuthorActivity.this);
                row.setPadding(Ui.dp(AuthorActivity.this, 8), Ui.dp(AuthorActivity.this, 10),
                        Ui.dp(AuthorActivity.this, 8), Ui.dp(AuthorActivity.this, 10));
                row.setBackgroundColor(pos % 2 == 0 ? p.paper : p.paperAlt);
                View spine = new View(AuthorActivity.this);
                spine.setBackgroundColor(p.primary);
                row.addView(spine, new LinearLayout.LayoutParams(Ui.dp(AuthorActivity.this, 3), Ui.dp(AuthorActivity.this, 62)));
                LinearLayout col = Ui.col(AuthorActivity.this);
                col.setPadding(Ui.dp(AuthorActivity.this, 12), 0, Ui.dp(AuthorActivity.this, 4), 0);
                h.title = Ui.text(AuthorActivity.this, "", 15.5f, p.ink, true);
                h.title.setTypeface(android.graphics.Typeface.create("serif", android.graphics.Typeface.NORMAL));
                h.title.setMaxLines(2); h.title.setEllipsize(TextUtils.TruncateAt.END);
                col.addView(h.title);
                h.py = Ui.text(AuthorActivity.this, "", 10.5f, p.accent, true);
                h.py.setMaxLines(1); h.py.setEllipsize(TextUtils.TruncateAt.END);
                col.addView(h.py);
                h.def = Ui.text(AuthorActivity.this, "", 11.5f, p.sub, false);
                h.def.setMaxLines(2); h.def.setEllipsize(TextUtils.TruncateAt.END);
                h.def.setPadding(0, Ui.dp(AuthorActivity.this, 2), 0, 0);
                col.addView(h.def);
                h.meta = Ui.text(AuthorActivity.this, "", 9.5f, p.sub, false);
                h.meta.setPadding(0, Ui.dp(AuthorActivity.this, 3), 0, 0);
                col.addView(h.meta);
                row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                TextView arrow = Ui.text(AuthorActivity.this, "›", 18, p.primary, true);
                arrow.setGravity(Gravity.CENTER);
                row.addView(arrow, new LinearLayout.LayoutParams(Ui.dp(AuthorActivity.this, 22), Ui.dp(AuthorActivity.this, 62)));
                cv = row;
            } else h = (Holder) cv.getTag();
            Entry e = works.get(pos);
            h.title.setText(e.text);
            h.py.setText(e.pinyin);
            h.def.setText(e.definition);
            String m = e.tagText();
            if (e.source.length() > 0) m += (m.length() > 0 ? "  ·  " : "") + e.source;
            h.meta.setText(m);
            final Entry item = e;
            cv.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Intent i = new Intent(AuthorActivity.this, CharacterActivity.class);
                    i.putExtra("text", item.text); i.putExtra("py", item.pinyin);
                    i.putExtra("def", item.defOffset >= 0 ? "" : item.definition);
                    i.putExtra("defOffset", item.defOffset); i.putExtra("defLen", item.defLen); i.putExtra("rad", item.radical);
                    i.putExtra("st", item.strokes); i.putExtra("kind", item.kind);
                    i.putExtra("region", item.region); i.putExtra("lang", item.lang);
                    i.putExtra("tags", item.tags); i.putExtra("author", item.author);
                    i.putExtra("notes", item.notes); i.putExtra("source", item.source);
                    startActivity(i);
                }
            });
            cv.setTag(h);
            cv.setAlpha(0f); cv.setTranslationX(Ui.dp(AuthorActivity.this, 12));
            cv.animate().alpha(1f).translationX(0f).setDuration(190L + (pos % 5) * 22L).start();
            return cv;
        }
    }

    private static final class Holder { TextView title, py, def, meta; }
}
