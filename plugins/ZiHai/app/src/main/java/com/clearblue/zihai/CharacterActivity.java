package com.clearblue.zihai;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/**
 * 条目详情页。
 * 这里刻意不为所有分类套同一个模板：汉字、成语、诗词、小说、短句、民族文字
 * 各自有独立的骨架，字体、留白、标题层级和注释区都按体裁重新排。
 */
public class CharacterActivity extends Activity {
    private Palette p;
    private String text, py, def, rad, st, kind, region, lang, tags, author, notes, source;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        
        SpringStyle.install(this);
L10n.init(this);
        p = Palette.of(this);
        getWindow().setStatusBarColor(p.primaryDeep);
        text = n(getIntent().getStringExtra("text"));
        py = n(getIntent().getStringExtra("py"));
        def = n(getIntent().getStringExtra("def"));
        int defOffset = getIntent().getIntExtra("defOffset", -1);
        int defLen = getIntent().getIntExtra("defLen", 0);
        if (defOffset >= 0 && defLen > 0) {
            String full = HanziStore.definition(defOffset, defLen);
            if (full != null && full.length() > 0) def = full;
        }
        rad = n(getIntent().getStringExtra("rad"));
        st = n(getIntent().getStringExtra("st"));
        kind = n(getIntent().getStringExtra("kind"));
        region = n(getIntent().getStringExtra("region"));
        lang = n(getIntent().getStringExtra("lang"));
        tags = n(getIntent().getStringExtra("tags"));
        author = n(getIntent().getStringExtra("author"));
        notes = n(getIntent().getStringExtra("notes"));
        source = n(getIntent().getStringExtra("source"));
        build();
    }

    private String n(String v) { return v == null ? "" : v; }

    private void build() {
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(p.bg);
        root.addView(topBar(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(false);
        LinearLayout body = Ui.col(this);
        body.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), Ui.dp(this, 30));
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        if (isHanzi()) hanziLayout(body);
        else if ("idiom".equals(kind)) idiomLayout(body);
        else if (isPoetry()) poetryLayout(body);
        else if (isFiction()) fictionLayout(body);
        else if (isPhrase()) phraseLayout(body);
        else if (isQuote()) quoteLayout(body);
        else scriptLayout(body);

        setContentView(root);
        body.setAlpha(0f);
        body.setTranslationY(Ui.dp(this, 14));
        body.animate().alpha(1f).translationY(0f).setDuration(300).start();
    }

    private View topBar() {
        LinearLayout top = Ui.row(this);
        top.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 4));
        TextView back = Ui.text(this, "‹", 27, p.primaryDeep, true);
        back.setGravity(Gravity.CENTER);
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        top.addView(back, new LinearLayout.LayoutParams(Ui.dp(this, 42), Ui.dp(this, 42)));
        TextView label = Ui.textFont(this, typeKicker(), 9.5f, p.primaryDeep, Fonts.META, true);
        label.setLetterSpacing(0.2f);
        top.addView(label, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView copy = Ui.textFont(this, L10n.tr("复制", "複製", "Copy"), 11, p.primaryDeep, Fonts.UI, true);
        copy.setPadding(Ui.dp(this, 11), Ui.dp(this, 6), Ui.dp(this, 11), Ui.dp(this, 6));
        copy.setBackground(Ui.stroke(this, p.paper, 10, p.line, 1));
        copy.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { copyAll(); }
        });
        top.addView(copy);
        return top;
    }

    private void copyAll() {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        StringBuilder s = new StringBuilder();
        if (!author.isEmpty()) s.append(author).append('\n');
        s.append(text).append("  ").append(py).append('\n').append(def);
        if (!notes.isEmpty()) s.append("\n【注】").append(notes);
        if (!source.isEmpty()) s.append("\n【出处】").append(source);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("字海", s.toString()));
        Toast.makeText(this, L10n.tr("已复制", "已複製", "Copied"), Toast.LENGTH_SHORT).show();
    }

    // ---------- 汉字：字帖式 ----------
    private void hanziLayout(LinearLayout body) {
        FrameLayout plate = new FrameLayout(this);
        plate.setBackground(Ui.stroke(this, p.paper, 22, p.line, 1));
        TextView grid = Ui.glyph(this, text, glyphSize(text.length()), p.primaryDeep);
        grid.setGravity(Gravity.CENTER);
        plate.addView(grid, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        body.addView(plate, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 210)));

        TextView pyv = Ui.textFont(this, py, 22, p.accent, Fonts.META, true);
        pyv.setGravity(Gravity.CENTER);
        pyv.setLetterSpacing(0.08f);
        pyv.setPadding(0, Ui.dp(this, 14), 0, 0);
        body.addView(pyv);

        if (!tags.isEmpty()) {
            TextView t = Ui.textFont(this, tagText(tags), 10.5f, p.primaryDeep, Fonts.UI, true);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, Ui.dp(this, 4), 0, 0);
            body.addView(t);
        }

        section(body, L10n.tr("释 义", "釋 義", "MEANING"));
        TextView meaning = Ui.textFont(this, def, 16, p.ink, Fonts.HANZI, false);
        meaning.setLineSpacing(Ui.dp(this, 8), 1.08f);
        body.addView(meaning);

        section(body, L10n.tr("字 形", "字 形", "FORM"));
        LinearLayout facts = Ui.row(this);
        fact(facts, L10n.tr("部首", "部首", "Radical"), rad);
        fact(facts, L10n.tr("笔画", "筆畫", "Strokes"), st);
        fact(facts, L10n.tr("分类", "分類", "Type"), typeLabel(kind));
        body.addView(facts);
        if (!region.isEmpty()) metaLine(body, L10n.tr("地区", "地區", "Region"), region);
        if (!lang.isEmpty()) metaLine(body, L10n.tr("语言", "語言", "Language"), lang);

        footer(body);
    }

    // ---------- 成语：字牌 + 释义 ----------
    private void idiomLayout(LinearLayout body) {
        TextView title = Ui.textFont(this, text, text.length() >= 8 ? 26f : 34f, p.ink, Fonts.IDIOM, true);
        title.setGravity(Gravity.CENTER);
        title.setLetterSpacing(0.04f);
        title.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 4));
        body.addView(title);

        if (!py.isEmpty()) {
            TextView pv = Ui.textFont(this, py, 12.5f, p.accent, Fonts.META, true);
            pv.setGravity(Gravity.CENTER);
            pv.setLetterSpacing(0.08f);
            body.addView(pv);
        }

        LinearLayout tiles = Ui.row(this);
        tiles.setGravity(Gravity.CENTER);
        tiles.setPadding(0, Ui.dp(this, 14), 0, Ui.dp(this, 4));
        for (int i = 0; i < text.length(); i++) {
            TextView c = Ui.textFont(this, String.valueOf(text.charAt(i)), 26, p.primaryDeep, Fonts.HANZI, true);
            c.setGravity(Gravity.CENTER);
            c.setBackground(Ui.stroke(this, p.paperAlt, 10, p.primary, 1));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(this, 46), Ui.dp(this, 52));
            lp.rightMargin = Ui.dp(this, 6);
            tiles.addView(c, lp);
        }
        body.addView(tiles);

        section(body, L10n.tr("释 义", "釋 義", "MEANING"));
        TextView meaning = Ui.textFont(this, def, 15.5f, p.ink, Fonts.UI, false);
        meaning.setLineSpacing(Ui.dp(this, 7), 1.08f);
        meaning.setBackground(Ui.bg(this, p.paperAlt, 14));
        meaning.setPadding(Ui.dp(this, 15), Ui.dp(this, 13), Ui.dp(this, 15), Ui.dp(this, 13));
        body.addView(meaning);

        if (!source.isEmpty()) metaLine(body, L10n.tr("出处", "出處", "Source"), source);
        notesBlock(body);
        footer(body);
    }

    // ---------- 诗词 / 典籍：竖排诗笺 ----------
    private void poetryLayout(LinearLayout body) {
        LinearLayout head = Ui.col(this);
        head.setGravity(Gravity.CENTER_HORIZONTAL);
        head.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 16));
        TextView seal = Ui.textFont(this, typeLabel(kind), 9.5f, p.onPrimary, Fonts.UI, true);
        seal.setGravity(Gravity.CENTER);
        seal.setPadding(Ui.dp(this, 10), Ui.dp(this, 4), Ui.dp(this, 10), Ui.dp(this, 4));
        seal.setBackground(Ui.bg(this, p.primaryDeep, 5));
        head.addView(seal);

        TextView title = Ui.textFont(this, text, text.length() > 18 ? 21f : 27f, p.ink, Fonts.POETRY, true);
        title.setGravity(Gravity.CENTER);
        title.setMaxLines(5);
        title.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 4));
        head.addView(title);

        String by = author.isEmpty() ? L10n.tr("佚名", "佚名", "Anonymous") : author;
        if (!source.isEmpty()) by += " · " + source;
        TextView au = Ui.textFont(this, by, 11.5f, p.sub, Fonts.META, false);
        au.setGravity(Gravity.CENTER);
        head.addView(au);

        View rule = new View(this);
        rule.setBackgroundColor(p.line);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(Ui.dp(this, 46), Ui.dp(this, 1));
        rlp.topMargin = Ui.dp(this, 12);
        head.addView(rule, rlp);
        body.addView(head);

        TextView verse = Ui.textFont(this, verseText(def), 17.5f, p.ink, Fonts.POETRY, false);
        verse.setGravity(Gravity.CENTER);
        verse.setLineSpacing(Ui.dp(this, 10), 1.12f);
        verse.setPadding(Ui.dp(this, 4), Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 18));
        body.addView(verse);

        notesBlock(body);
        footer(body);
    }

    private String verseText(String s) {
        if (s == null || s.length() == 0) return "";
        if (s.contains("\n")) return s;
        // 无换行的诗，按句号/问号/感叹号重新分行；长句保持原样，不硬切。
        return s.replace("。", "。\n").replace("？", "？\n").replace("！", "！\n").trim();
    }

    // ---------- 小说 / 话本：书页式 ----------
    private void fictionLayout(LinearLayout body) {
        LinearLayout head = Ui.row(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView drop = Ui.textFont(this, "story".equals(kind) ? "篇" : "回", 34, p.accent, Fonts.POETRY, true);
        drop.setGravity(Gravity.CENTER);
        drop.setBackground(Ui.stroke(this, p.paperAlt, 14, p.accent, 1));
        head.addView(drop, new LinearLayout.LayoutParams(Ui.dp(this, 56), Ui.dp(this, 56)));
        LinearLayout hc = Ui.col(this);
        hc.setPadding(Ui.dp(this, 12), 0, 0, 0);
        TextView title = Ui.textFont(this, text, 22, p.ink, Fonts.FICTION, true);
        title.setMaxLines(4);
        hc.addView(title);
        String by = (author.isEmpty() ? L10n.tr("佚名", "佚名", "Anonymous") : author)
                + (source.isEmpty() ? "" : " · " + source);
        hc.addView(Ui.textFont(this, by, 11, p.sub, Fonts.META, false));
        head.addView(hc, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        body.addView(head);

        View rule = new View(this);
        rule.setBackgroundColor(p.line);
        body.addView(rule, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 1)));

        TextView textView = Ui.textFont(this, indent(def), 15.5f, p.ink, Fonts.FICTION, false);
        textView.setLineSpacing(Ui.dp(this, 9), 1.12f);
        textView.setPadding(0, Ui.dp(this, 16), 0, Ui.dp(this, 16));
        body.addView(textView);

        notesBlock(body);
        footer(body);
    }

    private String indent(String s) {
        if (s == null || s.length() == 0) return "";
        return "\u3000\u3000" + s.replace("\n", "\n\u3000\u3000");
    }

    // ---------- 短句：引语卡 ----------
    private void phraseLayout(LinearLayout body) {
        LinearLayout card = Ui.col(this);
        card.setBackground(Ui.bg(this, p.paperAlt, 20));
        card.setPadding(Ui.dp(this, 20), Ui.dp(this, 16), Ui.dp(this, 20), Ui.dp(this, 18));
        TextView q = Ui.textFont(this, "“", 44, p.accent, Fonts.POETRY, true);
        q.setIncludeFontPadding(false);
        card.addView(q);
        TextView line = Ui.textFont(this, text, text.length() > 24 ? 20f : 25f, p.ink, Fonts.PHRASE, false);
        line.setLineSpacing(Ui.dp(this, 8), 1.1f);
        card.addView(line);
        String by = author.isEmpty() ? (source.isEmpty() ? "" : source) : author;
        if (!by.isEmpty()) {
            TextView au = Ui.textFont(this, "— " + by, 11.5f, p.sub, Fonts.META, false);
            au.setGravity(Gravity.END);
            au.setPadding(0, Ui.dp(this, 8), 0, 0);
            card.addView(au);
        }
        body.addView(card);

        section(body, L10n.tr("释 义", "釋 義", "MEANING"));
        TextView d = Ui.textFont(this, def, 15, p.ink, Fonts.UI, false);
        d.setLineSpacing(Ui.dp(this, 6), 1.08f);
        body.addView(d);
        notesBlock(body);
        footer(body);
    }

    // ---------- 名人名言：引语卡 + 出处 ----------
    private void quoteLayout(LinearLayout body) {
        TextView seal = Ui.textFont(this, L10n.tr("名 言", "名 言", "QUOTE"), 10, p.onPrimary, Fonts.UI, true);
        seal.setLetterSpacing(0.18f);
        seal.setPadding(Ui.dp(this, 10), Ui.dp(this, 4), Ui.dp(this, 10), Ui.dp(this, 4));
        seal.setBackground(Ui.bg(this, p.primaryDeep, 8));
        body.addView(seal);

        LinearLayout card = Ui.col(this);
        card.setBackground(Ui.bg(this, p.paperAlt, 20));
        card.setPadding(Ui.dp(this, 20), Ui.dp(this, 14), Ui.dp(this, 20), Ui.dp(this, 18));
        TextView q = Ui.textFont(this, "“", 44, p.accent, Fonts.POETRY, true);
        q.setIncludeFontPadding(false);
        card.addView(q);
        TextView line = Ui.textFont(this, text, text.length() > 28 ? 20f : 25f, p.ink, Fonts.POETRY, false);
        line.setLineSpacing(Ui.dp(this, 9), 1.12f);
        card.addView(line);
        if (!author.isEmpty()) {
            TextView au = Ui.textFont(this, "— " + author, 12, p.sub, Fonts.META, false);
            au.setGravity(Gravity.END);
            au.setPadding(0, Ui.dp(this, 10), 0, 0);
            card.addView(au);
        }
        body.addView(card);

        if (!source.isEmpty()) {
            section(body, L10n.tr("出 处", "出 處", "SOURCE"));
            body.addView(Ui.textFont(this, source, 15, p.ink, Fonts.POETRY, false));
        }
        if (!def.isEmpty()) {
            section(body, L10n.tr("说 明", "說 明", "NOTE"));
            TextView d = Ui.textFont(this, def, 14, p.ink, Fonts.UI, false);
            d.setLineSpacing(Ui.dp(this, 5), 1.08f);
            body.addView(d);
        }
        notesBlock(body);
        footer(body);
    }

    // ---------- 民族 / 方言：标本卡 ----------
    private void scriptLayout(LinearLayout body) {
        LinearLayout card = Ui.row(this);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setBackground(Ui.bg(this, p.paperAlt, 18));
        card.setPadding(Ui.dp(this, 18), Ui.dp(this, 18), Ui.dp(this, 18), Ui.dp(this, 18));
        TextView glyph = Ui.textFont(this, text, text.length() > 6 ? 24f : 40f, p.primaryDeep, Fonts.HANZI, false);
        glyph.setGravity(Gravity.CENTER);
        card.addView(glyph, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.2f));
        LinearLayout c = Ui.col(this);
        c.addView(Ui.textFont(this, py, 15, p.accent, Fonts.META, true));
        if (!region.isEmpty()) c.addView(Ui.textFont(this, region, 11, p.sub, Fonts.UI, false));
        if (!lang.isEmpty()) c.addView(Ui.textFont(this, lang, 11, p.sub, Fonts.UI, false));
        card.addView(c, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        body.addView(card);

        section(body, L10n.tr("释 义", "釋 義", "MEANING"));
        TextView d = Ui.textFont(this, def, 15, p.ink, Fonts.UI, false);
        d.setLineSpacing(Ui.dp(this, 6), 1.08f);
        body.addView(d);
        footer(body);
    }

    // ---------- 共用小件 ----------
    private void section(LinearLayout body, String title) {
        TextView t = Ui.textFont(this, title, 10, p.primaryDeep, Fonts.META, true);
        t.setLetterSpacing(0.16f);
        t.setPadding(0, Ui.dp(this, 22), 0, Ui.dp(this, 6));
        body.addView(t);
    }

    private void fact(LinearLayout row, String k, String v) {
        LinearLayout c = Ui.col(this);
        c.setPadding(0, 0, Ui.dp(this, 8), 0);
        c.addView(Ui.textFont(this, k, 9.5f, p.sub, Fonts.UI, false));
        c.addView(Ui.textFont(this, v.isEmpty() ? "—" : v, 13, p.ink, Fonts.META, true));
        row.addView(c, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    }

    private void metaLine(LinearLayout body, String k, String v) {
        LinearLayout r = Ui.row(this);
        r.setPadding(0, Ui.dp(this, 8), 0, 0);
        r.addView(Ui.text(this, k, 10.5f, p.sub, false),
                new LinearLayout.LayoutParams(Ui.dp(this, 62), ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView val = Ui.textFont(this, v.isEmpty() ? "—" : v, 12, p.ink, Fonts.UI, false);
        r.addView(val, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        body.addView(r);
    }

    private void notesBlock(LinearLayout body) {
        section(body, L10n.tr("注 释 · 解 析", "註 釋 · 解 析", "NOTES"));
        boolean has = !notes.isEmpty();
        TextView nv = Ui.textFont(this, has ? notes
                : L10n.tr("原书未附注释；本页保留原文与出处，不补写没有依据的释义。",
                "原書未附註釋；本頁保留原文與出處，不補寫沒有依據的釋義。",
                "The source has no commentary for this text; the original and source are kept, with no invented notes."),
                12.5f, has ? p.ink : p.sub, has ? Fonts.UI : Fonts.UI, false);
        nv.setLineSpacing(Ui.dp(this, 5), 1.06f);
        nv.setBackground(Ui.stroke(this, p.paperAlt, 14, p.line, 1));
        nv.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        body.addView(nv);
    }

    private void footer(LinearLayout body) {
        TextView note = Ui.textFont(this, L10n.tr("字、词、诗文与注释均离线保存在插件内。",
                "字、詞、詩文與註釋均離線保存在外掛內。",
                "Glyphs, words, texts and notes are stored offline inside the plugin."),
                10.5f, p.sub, Fonts.UI, false);
        note.setGravity(Gravity.CENTER);
        note.setPadding(0, Ui.dp(this, 22), 0, 0);
        body.addView(note);
    }

    private boolean isHanzi() {
        return "common".equals(kind) || "rare".equals(kind) || "exta".equals(kind);
    }
    private boolean isPoetry() {
        return "poem".equals(kind) || "ci".equals(kind) || "qu".equals(kind) || "book".equals(kind);
    }
    private boolean isFiction() { return "novel".equals(kind) || "story".equals(kind); }
    private boolean isPhrase() { return "phrase".equals(kind); }
    private boolean isQuote() { return "quote".equals(kind); }

    private String typeKicker() {
        if (isHanzi()) return L10n.tr("字 条", "字 條", "CHARACTER ENTRY");
        if ("idiom".equals(kind)) return L10n.tr("成 语 条", "成 語 條", "IDIOM ENTRY");
        if (isPoetry()) return L10n.tr("诗 文 条", "詩 文 條", "TEXT ENTRY");
        if (isFiction()) return L10n.tr("小 说 条", "小 說 條", "FICTION ENTRY");
        if (isPhrase()) return L10n.tr("短 句 条", "短 句 條", "LINE ENTRY");
        if (isQuote()) return L10n.tr("名 言 条", "名 言 條", "QUOTE ENTRY");
        return L10n.tr("语 言 条", "語 言 條", "LANGUAGE ENTRY");
    }

    private float glyphSize(int n) {
        if (n >= 10) return 22f;
        if (n >= 7) return 30f;
        if (n >= 5) return 36f;
        if (n == 4) return 44f;
        if (n == 3) return 52f;
        if (n == 2) return 60f;
        return 74f;
    }

    private String typeLabel(String kind) {
        if ("common".equals(kind)) return L10n.tr("常用汉字", "常用漢字", "Common Hanzi");
        if ("rare".equals(kind)) return L10n.tr("生僻汉字", "生僻漢字", "Rare Hanzi");
        if ("exta".equals(kind)) return L10n.tr("扩展 A 汉字", "擴展 A 漢字", "Extension A Hanzi");
        if ("ethnic".equals(kind)) return L10n.tr("民族文字", "民族文字", "Ethnic script");
        if ("dialect".equals(kind)) return L10n.tr("乡音", "鄉音", "Dialect");
        if ("idiom".equals(kind)) return L10n.tr("成语", "成語", "Idiom");
        if ("phrase".equals(kind)) return L10n.tr("短句", "短句", "Short line");
        if ("quote".equals(kind)) return L10n.tr("名人名言", "名人名言", "Famous quote");
        if ("poem".equals(kind)) return L10n.tr("古诗", "古詩", "Poem");
        if ("ci".equals(kind)) return L10n.tr("词", "詞", "Ci");
        if ("qu".equals(kind)) return L10n.tr("曲", "曲", "Qu");
        if ("book".equals(kind)) return L10n.tr("典籍", "典籍", "Classic");
        if ("novel".equals(kind)) return L10n.tr("长篇小说", "長篇小說", "Novel");
        if ("story".equals(kind)) return L10n.tr("短篇小说", "短篇小說", "Short story");
        return kind == null ? "—" : kind;
    }

    private String tagText(String tags) {
        if (tags == null || tags.length() == 0) return "";
        StringBuilder b = new StringBuilder();
        for (String t : tags.split(",")) {
            String v;
            if ("成语".equals(t)) v = L10n.tr("成语", "成語", "Idiom");
            else if ("二字".equals(t)) v = L10n.tr("二字", "二字", "2 chars");
            else if ("三字".equals(t)) v = L10n.tr("三字", "三字", "3 chars");
            else if ("四字".equals(t)) v = L10n.tr("四字", "四字", "4 chars");
            else if ("多字".equals(t)) v = L10n.tr("多字", "多字", "5+ chars");
            else if ("短句".equals(t)) v = L10n.tr("短句", "短句", "Short line");
            else if ("繁体".equals(t)) v = L10n.tr("繁体", "繁體", "Traditional");
            else if ("扩展A".equals(t)) v = L10n.tr("扩展 A", "擴展 A", "Extension A");
            else if ("民族".equals(t)) v = L10n.tr("民族", "民族", "Ethnic");
            else if ("方言".equals(t)) v = L10n.tr("方言", "方言", "Dialect");
            else if ("唐诗".equals(t)) v = L10n.tr("唐诗", "唐詩", "Tang poetry");
            else if ("宋词".equals(t)) v = L10n.tr("宋词", "宋詞", "Song ci");
            else if ("元曲".equals(t)) v = L10n.tr("元曲", "元曲", "Yuan qu");
            else if ("诗经".equals(t)) v = L10n.tr("诗经", "詩經", "Book of Songs");
            else if ("楚辞".equals(t)) v = L10n.tr("楚辞", "楚辭", "Chu ci");
            else if ("论语".equals(t)) v = L10n.tr("论语", "論語", "Analects");
            else if ("四书五经".equals(t)) v = L10n.tr("四书五经", "四書五經", "Four Books & Five Classics");
            else if ("蒙学".equals(t)) v = L10n.tr("蒙学", "蒙學", "Primers");
            else if ("纳兰词".equals(t)) v = L10n.tr("纳兰词", "納蘭詞", "Nalan ci");
            else if ("建安诗".equals(t)) v = L10n.tr("建安诗", "建安詩", "Jian'an poetry");
            else if ("五代词".equals(t)) v = L10n.tr("五代词", "五代詞", "Five Dynasties ci");
            else v = t;
            if (b.length() > 0) b.append(" · ");
            b.append(v);
        }
        return b.toString();
    }
}
