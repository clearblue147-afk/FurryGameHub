package com.clearblue.zihai;

public final class Entry {
    public final String text, pinyin, definition, radical, strokes, kind, region, lang, tags;
    public final String author, notes, source;
    /** 释义正文不再全部常驻堆；列表只留 preview，点开详情时按字节偏移从 TSV 读取全文。 */
    public final int defOffset, defLen;
    /** 预先归一化的短字段：搜索时不再对 13 万条重复做繁简、去调和去空格。 */
    public final String nText, nPinyin, nAuthor, nSource, nMeta;

    public Entry(String text, String pinyin, String definition, String radical,
                 String strokes, String kind, String region, String lang, String tags) {
        this(text, pinyin, definition, radical, strokes, kind, region, lang, tags, "", "", "");
    }

    public Entry(String text, String pinyin, String definition, String radical,
                 String strokes, String kind, String region, String lang, String tags,
                 String author, String notes, String source) {
        this(text, pinyin, definition, radical, strokes, kind, region, lang, tags,
                author, notes, source, -1, 0);
    }

    public Entry(String text, String pinyin, String definition, String radical,
                 String strokes, String kind, String region, String lang, String tags,
                 String author, String notes, String source, int defOffset, int defLen) {
        this.defOffset = defOffset;
        this.defLen = defLen;
        this.text = text; this.pinyin = pinyin; this.definition = definition;
        this.radical = radical; this.strokes = strokes; this.kind = kind;
        this.region = region; this.lang = lang; this.tags = tags == null ? "" : tags;
        this.author = author == null ? "" : author;
        this.notes = notes == null ? "" : notes;
        this.source = source == null ? "" : source;
        this.nText = Search.safeNorm(text);
        this.nPinyin = Search.safeNorm(pinyin);
        this.nAuthor = Search.safeNorm(this.author);
        this.nSource = Search.safeNorm(this.source);
        this.nMeta = Search.safeNorm(this.tags + " " + lang + " " + region);
    }

    public boolean isHanzi() {
        return "common".equals(kind) || "rare".equals(kind) || "exta".equals(kind);
    }

    public boolean isIdiom() { return "idiom".equals(kind); }

    public boolean isPhrase() { return "phrase".equals(kind); }

    public boolean isQuote() { return "quote".equals(kind); }

    public boolean isWord() { return isIdiom() || isPhrase(); }

    public boolean isPoetry() { return "poem".equals(kind) || "ci".equals(kind) || "qu".equals(kind); }

    public boolean isNovel() { return "novel".equals(kind) || "story".equals(kind); }

    public boolean isBook() { return "book".equals(kind) || isNovel(); }

    public boolean isLiterature() { return isPoetry() || isBook(); }

    /** 把数据里的中文标签转成当前语言；多个标签用 · 连接。 */
    public String tagText() {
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
            else if ("唐".equals(t)) v = L10n.tr("唐", "唐", "Tang");
            else if ("宋".equals(t)) v = L10n.tr("宋", "宋", "Song");
            else if ("元".equals(t)) v = L10n.tr("元", "元", "Yuan");
            else if ("先秦".equals(t)) v = L10n.tr("先秦", "先秦", "Pre-Qin");
            else if ("清".equals(t)) v = L10n.tr("清", "清", "Qing");
            else if ("汉末".equals(t)) v = L10n.tr("汉末", "漢末", "Late Han");
            else if ("五代".equals(t)) v = L10n.tr("五代", "五代", "Five Dynasties");
            else if ("章回小说".equals(t)) v = L10n.tr("章回小说", "章回小說", "Chapter novel");
            else if ("短篇文言小说".equals(t)) v = L10n.tr("短篇文言小说", "短篇文言小說", "Classical short story");
            else if ("话本小说".equals(t)) v = L10n.tr("话本小说", "話本小說", "Huaben story");
            else v = t;
            if (b.length() > 0) b.append(" · ");
            b.append(v);
        }
        return b.toString();
    }

    public String typeText() {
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

    public String label() {
        if ("ethnic".equals(kind)) return lang;
        if ("dialect".equals(kind)) return lang;
        if (isHanzi()) return tags.contains("繁体") ? "繁体" : ("exta".equals(kind) ? "扩展 A" : "汉字");
        return "";
    }

    /** 读取完整释义；列表行可能只持有 preview，详情页必须用这个。 */
    public String fullDefinition() {
        if (defOffset >= 0 && defLen > 0) {
            String full = HanziStore.definition(defOffset, defLen);
            if (full != null && full.length() > 0) return full;
        }
        return definition;
    }

    public int searchRank(String q) {
        String nq = Search.norm(q);
        if (nq.length() == 0) return 0;
        int base = Search.scoreNorm(nq, nText) * 12;
        if (nPinyin.length() > 0) {
            if (nPinyin.equals(nq)) base += 1500000;
            else if (nPinyin.startsWith(nq)) base += 700000;
            else if (nPinyin.contains(nq)) base += 160000;
        }
        if (isQuote()) {
            base += Search.scoreNorm(nq, nAuthor) * 6;
            base += Search.scoreNorm(nq, nSource) * 4;
            base += Search.scoreNorm(nq, nMeta) * 2;
        } else if (isLiterature()) {
            base += Search.scoreNorm(nq, nAuthor) * 6;
            base += Search.scoreNorm(nq, nMeta) * 2;
        }
        base += Search.scoreNorm(nq, nMeta) * 2;
        // 短字段没命中，才去扫长释义；避免每条都归一化几十万字的正文。
        if (base <= 0) {
            if (nText.contains(nq) || nPinyin.contains(nq) || nAuthor.contains(nq)
                    || nSource.contains(nq) || nMeta.contains(nq)) {
                base = 100;
            } else if (nq.length() >= 2 && definition.length() > 0 && definition.contains(q)) {
                base = 50;
            }
        }
        return base;
    }
}
