package com.clearblue.zihai;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** 独立简介页：不是弹窗，也不是主软件里的条款抽屉。 */
public class AboutActivity extends Activity {
    private Palette p;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        
        SpringStyle.install(this);
L10n.init(this);
        p = Palette.of(this);
        getWindow().setStatusBarColor(p.dark ? 0xFF08221B : 0xFF0B3D30);
        build();
    }

    private void build() {
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(p.bg);

        FrameLayout hero = new FrameLayout(this);
        hero.setBackground(Ui.gradient(this, new int[]{p.dark ? 0xFF08221B : 0xFF0B3D30,
                p.dark ? 0xFF0F3B2E : 0xFF146B51}, 0));
        LinearLayout top = Ui.row(this);
        top.setPadding(Ui.dp(this, 16), Ui.dp(this, 18), Ui.dp(this, 16), Ui.dp(this, 8));
        TextView back = Ui.text(this, "‹", 27, Color.WHITE, true);
        back.setGravity(Gravity.CENTER);
        back.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 12), 0);
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        top.addView(back, new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44)));
        TextView kicker = Ui.text(this, "A B O U T   T H E   S E A", 9.5f, 0xCCE5FFF6, true);
        kicker.setLetterSpacing(0.2f);
        top.addView(kicker, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView lang = Ui.textFont(this, L10n.label(), 10, 0xEEFFFFFF, Fonts.UI, true);
        lang.setGravity(Gravity.CENTER);
        lang.setPadding(Ui.dp(this, 9), Ui.dp(this, 5), Ui.dp(this, 9), Ui.dp(this, 5));
        lang.setBackground(Ui.stroke(this, 0x22FFFFFF, 10, 0x55FFFFFF, 1));
        lang.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { L10n.set(AboutActivity.this, L10n.next()); recreate(); }
        });
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        llp.rightMargin = Ui.dp(this, 8);
        top.addView(lang, llp);
        TextView ver = Ui.text(this, "1.4.0014", 10, 0xCCFFFFFF, false);
        top.addView(ver);
        hero.addView(top, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView ghost = Ui.glyph(this, "字", 130f, 0x1FFFFFFF);
        ghost.setRotation(-6);
        FrameLayout.LayoutParams glp = new FrameLayout.LayoutParams(Ui.dp(this, 160), Ui.dp(this, 160));
        glp.gravity = Gravity.RIGHT | Gravity.BOTTOM;
        glp.rightMargin = Ui.dp(this, -6); glp.bottomMargin = Ui.dp(this, -24);
        hero.addView(ghost, glp);

        LinearLayout heroBody = Ui.col(this);
        heroBody.setPadding(Ui.dp(this, 22), Ui.dp(this, 46), Ui.dp(this, 20), Ui.dp(this, 24));
        TextView t = Ui.text(this, L10n.tr("关于字海", "關於字海", "About Zi Hai"), 32, Color.WHITE, true);
        heroBody.addView(t);
        TextView sub = Ui.text(this, L10n.tr("一部可以一直往下滑的字书。", "一部可以一直往下滑的字書。",
                "A character book that keeps unfolding as you scroll."), 12.5f, 0xDDEBFFF6, false);
        sub.setPadding(0, Ui.dp(this, 4), 0, 0);
        heroBody.addView(sub);
        hero.addView(heroBody, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(hero, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 198)));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(false);
        LinearLayout body = Ui.col(this);
        body.setPadding(Ui.dp(this, 18), Ui.dp(this, 12), Ui.dp(this, 18), Ui.dp(this, 30));
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        block(body, "01", L10n.tr("收录范围", "收錄範圍", "What is inside"),
                L10n.tr("基本区 20,992 个汉字、扩展 A 区 6,592 个汉字，共 27,584 个字形；另收 30,929 条成语、40 条短句、222 条名人名言、140 条民族文字与乡音，以及 77,724 篇诗文小说典籍。简体、繁体、异体、二字/三字/四字/多字成语、短句、唐诗、宋词、元曲、先秦典籍与明清小说都在同一张字海里并列。",
                        "基本區 20,992 個漢字、擴展 A 區 6,592 個漢字，共 27,584 個字形；另收 30,929 條成語、40 條短句、222 條名人名言、140 條民族文字與鄉音，以及 77,724 篇詩文小說典籍。簡體、繁體、異體、二字/三字/四字/多字成語、短句、唐詩、宋詞、元曲、先秦典籍與明清小說都在同一張字海裡並列。",
                        "20,992 basic-block Hanzi plus 6,592 Extension A characters, 27,584 glyphs in total. Another 30,929 idioms, 40 short lines, 222 famous quotes, 140 ethnic/dialect entries and 77,724 poems/classics/novels live in the same sea: simplified, traditional, variant, idioms, Tang poems, Song ci, Yuan qu, pre-Qin classics and Ming-Qing novels side by side."));
        block(body, "02", L10n.tr("拼音与释义", "拼音與釋義", "Pinyin and meaning"),
                L10n.tr("常用字取自《新华字典》体系的拼音、部首、笔画与释义；扩展区生僻字补 Unihan 读音；原书有中文释义的逐条保留，原书只有英文注或没有释义的，明确写“暂无可靠中文释义”，不把英文注或模板当释义，也不补写。",
                        "常用字取自《新華字典》體系的拼音、部首、筆畫與釋義；擴展區生僻字補 Unihan 讀音，並以「部首、筆畫、使用場景」寫一條可讀的中文說明。釋義保留原始字典語氣，不做機器翻譯。",
                        "Common characters carry Xinhua-style pinyin, radical, strokes and meaning. Rare Extension A characters use Unihan readings and a readable Chinese note built from radical, strokes and usage. Definitions are not machine-translated."));
        block(body, "03", L10n.tr("民族文字与乡音", "民族文字與鄉音", "Ethnic scripts and local tongues"),
                L10n.tr("藏文、维吾尔文、蒙古文、彝文、壮文、哈萨克文、朝鲜文、满文各收常用词；粤语、吴语、闽南语、客家话、四川话、东北话收常见说法。它们是“常用条目库”，不冒充语言全集；读音用拉丁转写或方言拼音近似标注。",
                        "藏文、維吾爾文、蒙古文、彝文、壯文、哈薩克文、朝鮮文、滿文各收常用詞；粵語、吳語、閩南語、客家話、四川話、東北話收常見說法。它們是「常用條目庫」，不冒充語言全集；讀音用拉丁轉寫或方言拼音近似標註。",
                        "Tibetan, Uyghur, Mongolian, Yi, Zhuang, Kazakh, Korean and Manchu each include common words; Cantonese, Wu, Minnan, Hakka, Sichuanese and Northeastern include common expressions. These are curated starter sets, not claimed complete dictionaries. Readings use Latin or approximate dialect romanization."));
        block(body, "04", L10n.tr("为什么滑到才加载", "為什麼滑到才載入", "Why it loads as you scroll"),
                L10n.tr("136,639 条字、词、句、诗文、小说不是一次性铺成十三万多张视图。列表只创建屏幕内可见的字签，滑到下一屏才绑定下一批字形并做一次淡入横移动画。这样首屏不卡，也不会把全部字体一次性压进内存；结果超过 500 条时关闭逐行动画，检索只保留前 2,000 条。",
                        "136,639 條字、詞、句、詩文、小說不是一次性鋪成十三萬多張視圖。列表只建立螢幕內可見的字籤，滑到下一屏才綁定下一批字形並做一次淡入橫移動畫。這樣首屏不卡，也不會把全部字體一次性壓進記憶體；結果超過 500 條時關閉逐行動畫，檢索只保留前 2,000 條。",
                        "136,639 entries are not inflated into 136,639 views. The list only binds the rows visible on screen; the next screenful appears with a short fade-and-slide. First paint stays light and fonts are not all forced into memory at once; row animation stops above 500 results and search keeps only the top 2,000."));
        block(body, "05", L10n.tr("搜索与离线", "搜尋與離線", "Search and offline"),
                L10n.tr("可搜字形、拼音（可省声调）、简体或繁体字形、释义、作者、篇名、正文、注释、民族语言与地区。连续命中优先，隔开但顺序对得上的结果排后，命中的字母或汉字用珊瑚色标出。全部数据随插件离线打包，不联网、不读通讯录、不读存储。",
                        "可搜字形、拼音（可省聲調）、簡體或繁體字形、釋義、作者、篇名、正文、註釋、民族語言與地區。連續命中優先，隔開但順序對得上的結果排後，命中的字母或漢字用珊瑚色標出。全部資料隨外掛離線打包，不聯網、不讀通訊錄、不讀儲存。",
                        "Search glyphs, pinyin (tones optional), simplified or traditional variants, meanings, authors, titles, body text, notes, languages and regions. Contiguous matches rank first, gapped in-order matches after; matched letters or characters are marked in coral. Everything ships offline: no network, no contacts, no storage access."));
        block(body, "06", L10n.tr("边界与说明", "邊界與說明", "Boundaries"),
                L10n.tr("“全部汉字”指 Unicode 基本区与扩展 A 的字形范围，不等同于历代字书收录的全部异体。诗文部分只收公版古籍与开放数据；现代作品受版权保护，不能全量收入。原书没有注释的篇目，页面会明确写“原书未附注释”，不补写没有依据的赏析。民族文字与方言条目为常用精选，不代表语言全集。",
                        "「全部漢字」指 Unicode 基本區與擴展 A 的字形範圍，不等同於歷代字書收錄的全部異體。詩文部分只收公版古籍與開放資料；現代作品受版權保護，不能全量收入。原書沒有註釋的篇目，頁面會明確寫「原書未附註釋」，不補寫沒有依據的賞析。民族文字與方言條目為常用精選，不代表語言全集；生僻字釋義如與專業字書衝突，以專業字書為準。",
                        "“All Hanzi” means the Unicode Basic and Extension A ranges, not every variant ever recorded in historical dictionaries. The literature section contains public-domain classics and open data only; modern copyrighted works cannot be included in full. Where a source has no commentary, the page says so instead of inventing an interpretation. Ethnic and dialect entries are curated selections, not complete corpora."));

        block(body, "07", L10n.tr("成语与短句", "成語與短句", "Idioms and short lines"),
                L10n.tr("成语部分覆盖二字、三字、四字和多字，释义保留原字典的解释并附出处；短句选常见名句、格言和诗文，标出作者或典籍；名人名言单独成类，按作者、出处和主题标签归类。它们和单字一样有拼音、释义、分类、地区，点开是独立详情页，也能被搜索命中。",
                        "成語部分覆蓋二字、三字、四字和多字，釋義保留原字典的解釋並附出處；短句選常見名句、格言和詩文，標出作者或典籍；名人名言單獨成類，按作者、出處和主題標籤歸類。它們和單字一樣有拼音、釋義、分類、地區，點開是獨立詳情頁，也能被搜尋命中。",
                        "Idioms cover 2, 3, 4 and 5+ characters, keeping the dictionary explanation and source; short lines select well-known quotes, maxims and verse with author or classic noted; famous quotes form their own category with author, source and theme tags. Like single characters, they carry pinyin, meaning, type and region, open into a full detail page and are searchable."));
        block(body, "08", L10n.tr("诗文与作家合集", "詩文與作家合集", "Poetry, classics and author collections"),
                L10n.tr("诗文小说部分共 116,796 篇：116,450 篇诗文典籍（83,403 首诗、22,133 首词、10,914 支曲，另 346 部典籍与作家小传；唐诗六万余首、宋诗两万余首、宋词两万余首、元曲一万余首，《诗经》《楚辞》《论语》《大学》《中庸》《孟子》、蒙学、纳兰词、曹操诗、五代词）和 1,134 篇小说。另收 52 位近代与现代作家小传，鲁迅《朝花夕拾》全文；仍在版权保护期的作家只收小传与代表作目，不塞全文。每篇保留题目、作者、正文、出处；原书带注的条目保留原注。作家总目 13,834 位，按作品数排列，点一位作家进入他一个人的合集页，作品按篇名排在一起，不散到其他页面。",
                        "詩文小說部分共 116,796 篇：116,450 篇詩文典籍（83,403 首詩、22,133 首詞、10,914 支曲，另 346 部典籍與作家小傳；唐詩六萬餘首、宋詩兩萬餘首、宋詞兩萬餘首、元曲一萬餘首，《詩經》《楚辭》《論語》《大學》《中庸》《孟子》、蒙學、納蘭詞、曹操詩、五代詞）和 1,134 篇小說。另收 52 位近代與現代作家小傳，魯迅《朝花夕拾》全文；仍在版權保護期的作家只收小傳與代表作目，不塞全文。每篇保留題目、作者、正文、出處；原書帶註的條目保留原註。作家總目 13,834 位，按作品數排列，點一位作家進入他一個人的合集頁，作品按篇名排在一起，不散到其他頁面。",
                        "The literature section now contains 116,796 works: 116,450 poems/classics and 1,134 fiction chapters/stories. Poetry: 62,000+ Tang poems, 21,000+ Song poems, 22,133 Song ci, 10,914 Yuan qu, plus the Book of Songs, Chu ci, Analects, Great Learning, Doctrine of the Mean, Mencius, primers, Nalan ci, Cao Cao and Five Dynasties ci. The modern section adds 52 late-Qing and modern writer profiles and Lu Xun’s 1928 collection Dawn Blossoms Plucked at Dusk; writers still in copyright get a profile and representative titles only, never full text. Fiction: Romance of the Three Kingdoms, Water Margin, Dream of the Red Chamber, Journey to the West, Strange Tales from a Chinese Studio, and the three Feng Menglong collections plus the two Ling Mengchu collections, split by chapter/story. Each keeps title, author, body and source; source notes are preserved where they exist. The author index has 13,834 writers, ordered by output, and every writer opens into one collection page where all works stay together."));
        categoryIndex(body);

        TextView foot = Ui.text(this, "字海 · 离线版 · 无作者服务器 · 无付费", 10.5f, p.sub, false);
        foot.setGravity(Gravity.CENTER);
        foot.setPadding(0, Ui.dp(this, 18), 0, Ui.dp(this, 10));
        body.addView(foot);

        setContentView(root);
        for (int i = 0; i < body.getChildCount(); i++) {
            View v = body.getChildAt(i);
            v.setAlpha(0f); v.setTranslationY(Ui.dp(this, 14));
            v.animate().alpha(1f).translationY(0f).setStartDelay(70L + i * 45L)
                    .setDuration(260L).start();
        }
    }

    /**
     * 分类索引：每个类别单独一行，用自己的字体和色标，不再拿一段通用文字概括全部。
     */
    private void categoryIndex(LinearLayout body) {
        TextView h = Ui.textFont(this, L10n.tr("分 类 索 引", "分 類 索 引", "CATEGORY INDEX"), 11, p.primaryDeep, Fonts.META, true);
        h.setLetterSpacing(0.16f);
        h.setPadding(0, Ui.dp(this, 20), 0, Ui.dp(this, 4));
        body.addView(h);
        TextView sub = Ui.text(this, L10n.tr("每一类单独计数，也单独排版。",
                "每一類單獨計數，也單獨排版。", "Each category has its own count and its own layout."), 11, p.sub, false);
        sub.setPadding(0, 0, 0, Ui.dp(this, 10));
        body.addView(sub);

        String[][] rows = {
                {"27,584", L10n.tr("汉字", "漢字", "Hanzi"), L10n.tr("基本区与扩展 A；单字帖式", "基本區與擴展 A；單字帖式", "Basic + Extension A; single-glyph plate"), Fonts.HANZI},
                {"30,929", L10n.tr("成语", "成語", "Idioms"), L10n.tr("二字到多字；字牌加释义", "二字到多字；字牌加釋義", "2 to 5+ chars; tiles plus gloss"), Fonts.IDIOM},
                {"40", L10n.tr("短句", "短句", "Short lines"), L10n.tr("引语卡式，标明作者", "引語卡式，標明作者", "Quote card with author"), Fonts.PHRASE},
                {"222", L10n.tr("名人名言", "名人名言", "Famous quotes"), L10n.tr("引语卡式，标作者与出处", "引語卡式，標作者與出處", "Quote card with author and source"), Fonts.POETRY},
                {"140", L10n.tr("民族与乡音", "民族與鄉音", "Ethnic & dialect"), L10n.tr("标本卡加转写", "標本卡加轉寫", "Specimen card with romanization"), Fonts.HANZI},
                {"83,403", L10n.tr("诗", "詩", "Poems"), L10n.tr("诗笺式，楷体居中", "詩箋式，楷體居中", "Verse sheet, Kai, centered"), Fonts.POETRY},
                {"22,133", L10n.tr("词", "詞", "Ci"), L10n.tr("词笺式，按句分行", "詞箋式，按句分行", "Ci sheet, line by clause"), Fonts.POETRY},
                {"10,914", L10n.tr("曲", "曲", "Qu"), L10n.tr("曲牌式，保留原行", "曲牌式，保留原行", "Qu sheet, original lines"), Fonts.POETRY},
                {"346", L10n.tr("典籍", "典籍", "Classics"), L10n.tr("书页式，经传分开", "書頁式，經傳分開", "Book page, classic separated"), Fonts.BOOK},
                {"460", L10n.tr("长篇小说", "長篇小說", "Novels"), L10n.tr("回目式，按回拆分", "回目式，按回拆分", "Chapter page, split by chapter"), Fonts.FICTION},
                {"674", L10n.tr("短篇小说", "短篇小說", "Short stories"), L10n.tr("篇目式，篇篇独立", "篇目式，篇篇獨立", "Story page, one story per entry"), Fonts.FICTION},
                {"13,834", L10n.tr("作家", "作家", "Writers"), L10n.tr("按朝代分组，一人一合集", "按朝代分組，一人一合集", "Grouped by dynasty, one collection each"), Fonts.META}};
        for (String[] r : rows) {
            LinearLayout row = Ui.row(this);
            row.setPadding(Ui.dp(this, 12), Ui.dp(this, 9), Ui.dp(this, 12), Ui.dp(this, 9));
            row.setBackground(Ui.bg(this, p.paperAlt, 10));
            TextView num = Ui.textFont(this, r[0], 14, p.primaryDeep, Fonts.META, true);
            num.setGravity(Gravity.END);
            LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(Ui.dp(this, 68), ViewGroup.LayoutParams.WRAP_CONTENT);
            np.rightMargin = Ui.dp(this, 10);
            row.addView(num, np);
            LinearLayout c = Ui.col(this);
            c.addView(Ui.textFont(this, r[1], 14, p.ink, r[3], true));
            c.addView(Ui.textFont(this, r[2], 10.5f, p.sub, Fonts.UI, false));
            row.addView(c, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(this, 6);
            body.addView(row, lp);
        }
        TextView sum = Ui.textFont(this, L10n.tr("合计 136,639 条：27,584 汉字 + 30,929 成语 + 40 短句 + 222 名言 + 140 民族乡音 + 76,590 诗文典籍 + 1,134 小说故事。",
                "合計 136,639 條：27,584 漢字 + 30,929 成語 + 40 短句 + 222 名言 + 140 民族鄉音 + 76,590 詩文典籍 + 1,134 小說故事。",
                "Total 136,639: 27,584 Hanzi + 30,929 idioms + 40 lines + 222 quotes + 140 ethnic/dialect + 76,590 poems/classics + 1,134 fiction chapters/stories."),
                11, p.sub, Fonts.META, false);
        sum.setLineSpacing(Ui.dp(this, 4), 1f);
        sum.setPadding(0, Ui.dp(this, 10), 0, 0);
        body.addView(sum);
    }

    private void block(LinearLayout body, String no, String title, String text) {
        LinearLayout card = Ui.col(this);
        card.setPadding(Ui.dp(this, 0), Ui.dp(this, 18), 0, Ui.dp(this, 18));
        LinearLayout head = Ui.row(this);
        TextView n = Ui.textFont(this, no, 10, p.primaryDeep, Fonts.META, true);
        n.setLetterSpacing(0.12f);
        n.setPadding(Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 8), Ui.dp(this, 4));
        n.setBackground(Ui.bg(this, p.chip, 8));
        head.addView(n);
        TextView t = Ui.textFont(this, title, 16, p.ink, Fonts.POETRY, true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.leftMargin = Ui.dp(this, 10);
        head.addView(t, lp);
        card.addView(head);

        if ("01".equals(no)) {
            LinearLayout stats = Ui.row(this);
            stats.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 2));
            stat(stats, "27,584", L10n.tr("字形", "字形", "glyphs"));
            stat(stats, "30,929", L10n.tr("成语", "成語", "idioms"));
            stat(stats, "77,724", L10n.tr("诗文小说", "詩文小說", "works"));
            card.addView(stats);
        } else if ("02".equals(no)) {
            LinearLayout sample = Ui.row(this);
            sample.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 6));
            TextView g = Ui.textFont(this, "永", 46, p.primaryDeep, Fonts.HANZI, false);
            g.setGravity(Gravity.CENTER);
            sample.addView(g, new LinearLayout.LayoutParams(Ui.dp(this, 74), Ui.dp(this, 64)));
            LinearLayout col = Ui.col(this);
            col.addView(Ui.textFont(this, "yǒng · 部首 水 · 5 画", 11, p.accent, Fonts.META, true));
            col.addView(Ui.textFont(this, L10n.tr("常用字：拼音、部首、笔画、释义", "常用字：拼音、部首、筆畫、釋義",
                    "Common Hanzi: pinyin, radical, strokes, meaning"), 12, p.ink, Fonts.HANZI, false));
            sample.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            card.addView(sample);
        } else if ("03".equals(no)) {
            HorizontalScrollView hs = new HorizontalScrollView(this);
            hs.setHorizontalScrollBarEnabled(false);
            LinearLayout chips = Ui.row(this);
            chips.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 6));
            String[] marks = {"藏", "维", "蒙", "彝", "壮", "哈", "朝", "满", "粤", "吴", "闽", "客", "川", "东"};
            for (String m : marks) {
                TextView c = Ui.textFont(this, m, 13, p.primaryDeep, Fonts.HANZI, false);
                c.setGravity(Gravity.CENTER);
                c.setBackground(Ui.stroke(this, p.paperAlt, 9, p.line, 1));
                LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(Ui.dp(this, 38), Ui.dp(this, 34));
                cp.rightMargin = Ui.dp(this, 5);
                chips.addView(c, cp);
            }
            hs.addView(chips);
            card.addView(hs);
        } else if ("04".equals(no)) {
            LinearLayout bar = Ui.row(this);
            bar.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 6));
            for (int i = 0; i < 5; i++) {
                View dot = new View(this);
                dot.setBackground(Ui.bg(this, i == 4 ? p.accent : p.primary, 5));
                LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(0, Ui.dp(this, 6), 1f);
                dp.rightMargin = Ui.dp(this, 5);
                bar.addView(dot, dp);
            }
            card.addView(bar);
        } else if ("05".equals(no)) {
            LinearLayout fake = Ui.row(this);
            fake.setPadding(Ui.dp(this, 12), Ui.dp(this, 9), Ui.dp(this, 12), Ui.dp(this, 9));
            fake.setBackground(Ui.stroke(this, p.paper, 11, p.line, 1));
            fake.addView(Ui.textFont(this, "⌕", 17, p.primaryDeep, Fonts.UI, true));
            TextView hint = Ui.textFont(this, L10n.tr("字形 / 拼音 / 释义 / 作者 / 正文 / 注释",
                    "字形 / 拼音 / 釋義 / 作者 / 正文 / 註釋", "glyph / pinyin / meaning / author / text / notes"),
                    10.5f, p.sub, Fonts.META, false);
            hint.setPadding(Ui.dp(this, 8), 0, 0, 0);
            fake.addView(hint, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            fp.topMargin = Ui.dp(this, 9);
            card.addView(fake, fp);
        } else if ("06".equals(no)) {
            LinearLayout warn = Ui.col(this);
            warn.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
            warn.setBackground(Ui.stroke(this, p.accentSoft, 12, p.accent, 1));
            warn.addView(Ui.textFont(this, "⚠  " + L10n.tr("边界", "邊界", "BOUNDARY"), 10.5f, p.accent, Fonts.META, true));
            TextView w = Ui.textFont(this, text, 12.5f, p.ink, Fonts.UI, false);
            w.setLineSpacing(Ui.dp(this, 4), 1f);
            w.setPadding(0, Ui.dp(this, 5), 0, 0);
            warn.addView(w);
            LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            wp.topMargin = Ui.dp(this, 9);
            card.addView(warn, wp);
            return;
        } else if ("07".equals(no)) {
            LinearLayout idiom = Ui.row(this);
            idiom.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 6));
            for (char c : "画龙点睛".toCharArray()) {
                TextView g = Ui.textFont(this, String.valueOf(c), 21, p.ink, Fonts.IDIOM, true);
                g.setGravity(Gravity.CENTER);
                g.setBackground(Ui.stroke(this, p.paperAlt, 8, p.primary, 1));
                LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40));
                gp.rightMargin = Ui.dp(this, 6);
                idiom.addView(g, gp);
            }
            card.addView(idiom);
        } else if ("08".equals(no)) {
            LinearLayout verse = Ui.row(this);
            verse.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 6));
            TextView q = Ui.textFont(this, L10n.tr("床前明月光\n疑是地上霜", "床前明月光\n疑是地上霜",
                    "Before my bed the bright moon shines;\nIt looks like frost upon the ground."),
                    17, p.primaryDeep, Fonts.POETRY, false);
            q.setLineSpacing(Ui.dp(this, 7), 1f);
            verse.addView(q);
            card.addView(verse);
        }

        TextView d = Ui.textFont(this, text, 12.8f, p.sub, Fonts.UI, false);
        d.setLineSpacing(Ui.dp(this, 4), 1f);
        d.setPadding(0, Ui.dp(this, 6), 0, 0);
        card.addView(d);
        View line = new View(this);
        line.setBackgroundColor(p.line);
        card.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 1)));
        body.addView(card);
    }

    private void stat(LinearLayout row, String num, String label) {
        LinearLayout col = Ui.col(this);
        col.setPadding(0, 0, Ui.dp(this, 6), 0);
        col.addView(Ui.textFont(this, num, 19, p.ink, Fonts.META, true));
        col.addView(Ui.textFont(this, label, 9.5f, p.sub, Fonts.UI, false));
        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    }

}
