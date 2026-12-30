package com.clearblue.furrygamehub.page;

import com.clearblue.furrygamehub.L10n;
import com.clearblue.furrygamehub.ui.LayoutCfg;
import com.clearblue.furrygamehub.data.CloudCard;
import com.clearblue.furrygamehub.ui.CopyHint;
import com.clearblue.furrygamehub.ui.DefaultAvatar;
import com.clearblue.furrygamehub.data.ProfileStore;
import com.clearblue.furrygamehub.ui.GlassPages;
import com.clearblue.furrygamehub.ui.GlassStyle;
import com.clearblue.furrygamehub.ui.Pages;
import com.clearblue.furrygamehub.ui.Palette;
import com.clearblue.furrygamehub.ui.Spin;
import com.clearblue.furrygamehub.ui.Ui;
import com.clearblue.furrygamehub.core.SystemBars;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.text.TextUtils;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;

/**
 * 用户：公开名片的人都在这里。
 *
 * 上面一行是按 ID 直接找人；下面是随机推荐——每次进来都重新洗牌，
 * 不按任何顺序排，一页最多 50 个人，只显示头像、名称和 ID。
 */
public class PageUsers extends android.widget.FrameLayout implements com.clearblue.furrygamehub.ui.LightPage {

    private static final int PAGE = 50;

    /* 用户列表缓存：切走再回来不再重新拉；只有下拉刷新、切换来源、或者进程被杀才会重读。
       以前每次进这一页都重连云端，回来一次转一次，纯属浪费。 */
    private static final ArrayList<JSONArray> CACHE = new ArrayList<JSONArray>();
    private static int cacheAt = -1;
    private static boolean cacheDone = false;
    private static String cacheSrc = "";

    private final Activity a;
    private final Palette p;
    private final LinearLayout list;
    private final LinearLayout pager;
    private final TextView hint;
    /** hint 行里那枚转圈：数据到了就要停，不能一直在那转。 */
    private Spin hintSpin;

    /** 列表筛选：all / ti（有称号）/ on（在线）/ seen（三天内来过）。 */
    private String userFilter = "all";
    /** 列表内的关键词：按名字或称号搜，只在当前这批里筛。 */
    private String userQuery = "";
    /** 排序：rand 随机（默认）、seen 最近来过、name 名字。 */
    private String userSort = "rand";

    private final ArrayList<JSONArray> batches = new ArrayList<JSONArray>();
    private int at = -1;
    private boolean loading;
    /** 这一批不足一页：说明所有人都已在列表里，翻不出下一页了。 */
    private boolean exhausted;
    /** 列表来源说明：云端目录被清空时显示的是本机存下的那群人。 */
    private String srcNote = "";
    /** 「本机这份是不是最新」那一条，单独一块显示，颜色跟着状态走。 */
    private TextView statusView;
    private EditText pageBox;
    private int gen;
    /** 当前来源：gt = Gitee，gh = GitHub，mq = 云端。 */
    private String src;
    private final LinearLayout toggle;

    public PageUsers(final Activity activity, final Palette palette, LayoutCfg cfg,
                     final Pages.Host host) {
        super(activity);
        this.a = activity;
        this.p = palette;
        Pages.PageShell sh = Pages.shell(this, a, p, cfg);
        Pages.header(a, p, sh.header,
                L10n.tr(a, "用户", "使用者", "Users"),
                L10n.tr(a, "输入 ID 直接找人，或者从下面随机逛逛", "輸入 ID 直接找人，或者從下面隨機逛逛",
                        "Search an ID, or just browse a random batch"));

        src = CloudCard.userSource(a);
        toggle = Ui.row(a);
        toggle.setGravity(Gravity.CENTER_VERTICAL);
        android.widget.FrameLayout.LayoutParams tlp = new android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.gravity = Gravity.TOP | Gravity.END;
        tlp.topMargin = SystemBars.top() + Ui.dp(a, 12);
        tlp.rightMargin = SystemBars.right() + Ui.dp(a, 14);
        addView(toggle, tlp);
        paintToggle();

        // ---- 按 ID 找人 ----
        LinearLayout find = panel();
        find.addView(label(L10n.tr(a, "按 ID 找用户", "按 ID 找使用者", "Find by ID")));
        LinearLayout row = Ui.row(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, Ui.dp(a, 6), 0, 0);
        final EditText q = new EditText(a);
        q.setTextSize(14.5f);
        q.setTextColor(p.text);
        q.setHintTextColor(p.textSub);
        q.setHint(L10n.tr(a, "对方的名片 ID", "對方的名片 ID", "Their card ID"));
        q.setBackground(null);
        q.setSingleLine(true);
        q.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        q.setPadding(0, Ui.dp(a, 6), 0, Ui.dp(a, 6));
        row.addView(q, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView go = pill(L10n.tr(a, "查看", "查看", "Open"), true);
        go.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String id = q.getText() == null ? "" : q.getText().toString().trim();
                if (id.length() == 0) {
                    Toast.makeText(a, L10n.tr(a, "先输入一个 ID", "先輸入一個 ID", "Enter an ID first"),
                            Toast.LENGTH_SHORT).show();
                    return;
                }
                CloudCardActivity.open(a, id);
            }
        });
        row.addView(go);
        find.addView(row);
        sh.body.addView(find);
        sh.body.addView(Ui.spacer(a, 14));

        Pages.sectionTitle(activity, palette, sh.body,
                L10n.tr(a, "推荐用户", "推薦使用者", "Suggested"));
        statusView = Ui.tv(a, "", 11.5f, p.textSub);
        statusView.setPadding(0, Ui.dp(a, 2), 0, Ui.dp(a, 2));
        statusView.setVisibility(View.GONE);
        if (GlassStyle.on(a)) GlassPages.legible(a, p, statusView);
        sh.body.addView(statusView);

        /* 读用户列表要等云端回包：转圈 + 文字，别只丢一行「正在读取」 */
        LinearLayout hintRow = Ui.row(a);
        hintRow.setGravity(Gravity.CENTER_VERTICAL);
        hintRow.setPadding(0, Ui.dp(a, 4), 0, Ui.dp(a, 8));
        hintSpin = new Spin(a, Spin.colorOf(a, p), 2.4f);
        hintRow.addView(hintSpin, new LinearLayout.LayoutParams(Ui.dp(a, 16), Ui.dp(a, 16)));
        hint = Ui.tv(a, L10n.tr(a, "正在读取…", "正在讀取…", "Loading…"), 12.5f, p.textSub);
        hint.setPadding(Ui.dp(a, 9), 0, 0, 0);
        if (GlassStyle.on(a)) GlassPages.legible(a, p, hint);
        hintRow.addView(hint, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        sh.body.addView(hintRow);

        list = Ui.col(a);
        sh.body.addView(list, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        pager = Ui.row(a);
        pager.setGravity(Gravity.CENTER_VERTICAL);
        pager.setPadding(0, Ui.dp(a, 12), 0, 0);
        sh.body.addView(pager);

        /* 下拉到底：真的重新拉第一页，不再是只会弹回去的摆设 */
        try {
            sh.scroll.setOnPull(new com.clearblue.furrygamehub.ui.BounceScrollView.OnPull() {
                @Override public void onPull() { refresh(); }
            });
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PageUsers"); }

        /* 之前已经拉过、来源也没换：直接把缓存画出来，不再连一次云端 */
        if (!CACHE.isEmpty() && cacheSrc.equals(src)) {
            batches.addAll(CACHE);
            at = cacheAt;
            exhausted = cacheDone;
            loading = false;
            render();
            paintPager();
        } else {
            load();
        }
    }

    // ------------------------------------------------------------------ 数据

    private void paintToggle() {
        toggle.removeAllViews();
        /* Gitee 排最前：这是国内普通网络里唯一稳的一条，先让人看到它 */
        toggle.addView(srcChip("Gitee", "gt"));
        toggle.addView(Ui.hspacer(a, 6));
        toggle.addView(srcChip("GitHub", "gh"));
        toggle.addView(Ui.hspacer(a, 6));
        toggle.addView(srcChip(L10n.tr(a, "云端", "雲端", "Cloud"), "mq"));
    }

    private TextView srcChip(String text, final String key) {
        final boolean on = key.equals(src);
        TextView t = Ui.tv(a, text, 11.5f, on ? (p.dark ? 0xFF0B1F19 : 0xFFFFFFFF) : p.text, true);
        t.setPadding(Ui.dp(a, 12), Ui.dp(a, 6), Ui.dp(a, 12), Ui.dp(a, 6));
        t.setBackground(Ui.bg(a, on ? p.primary : (p.dark ? 0x33FFFFFF : 0x1A000000), 16f));
        t.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (key.equals(src)) return;
                src = key;
                CloudCard.setUserSource(a, key);
                paintToggle();
                batches.clear();
                at = -1;
                loading = false;
                load();
            }
        });
        return t;
    }

    /** 用户目录变了（注销、发称号、管理层清号）：只重拉列表，整页不重建。 */
    @Override
    public void lightRefresh(java.util.Set<String> scopes) {
        if (scopes == null) return;
        if (scopes.contains(com.clearblue.furrygamehub.data.Rev.TITLE)
                || scopes.contains(com.clearblue.furrygamehub.data.Rev.ACCOUNT)
                || scopes.contains(com.clearblue.furrygamehub.data.Rev.MGMT)
                || scopes.contains(com.clearblue.furrygamehub.data.Rev.ALL)) {
            try { refresh(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PageUsers"); }
        }
        com.clearblue.furrygamehub.data.Rev.markRendered(a);
    }

    /** 下拉刷新：丢掉分页、从头再拉一次，并重写缓存。 */
    private void refresh() {
        CACHE.clear();
        cacheAt = -1;
        cacheDone = false;
        batches.clear();
        at = -1;
        exhausted = false;
        loading = false;
        gen++;
        load();
    }

    /** 数据落地后同步一份到静态缓存，供切页回来直接用。 */
    private void saveCache() {
        CACHE.clear();
        CACHE.addAll(batches);
        cacheAt = at;
        cacheDone = exhausted;
        cacheSrc = src;
    }

    private void load() {
        final int my = ++gen;
        loading = true;
        hint.setVisibility(View.VISIBLE);
        if (batches.isEmpty()) {
            srcNote = "";
            paintStatus("", 0);
            setHint(L10n.tr(a, "正在读取…", "正在讀取…", "Loading…"));
            list.removeAllViews();
        } else {
            setHint(L10n.tr(a, "正在读取下一页…", "正在讀取下一頁…", "Loading next page…"));
            paintPager();   // 旧内容留着，按钮先置灰，避免连点堆请求
        }
        CloudCard.ListDone cb = new CloudCard.ListDone() {
            @Override public void ok(final JSONArray users) {
                a.runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (my != gen) return;
                        loading = false;
                        // 切掉后面可能存在的旧批次，再压入新的一批
                        while (batches.size() > at + 1) batches.remove(batches.size() - 1);
                        batches.add(users);
                        at = batches.size() - 1;
                        exhausted = users.length() < PAGE;
                        saveCache();
                        render();
                    }
                });
            }
            @Override public void fail(final String msg) {
                a.runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (my != gen) return;
                        loading = false;
                        paintStatus("", 0);
                        setHint(msg);
                    }
                });
            }

            @Override public void note(final String text) {
                a.runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (my != gen) return;
                        srcNote = text;
                    }
                });
            }

            @Override public void status(final String text, final int kind) {
                a.runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (my != gen) return;
                        paintStatus(text, kind);
                    }
                });
            }
        };
        if ("mq".equals(src)) CloudCard.mqListUsers(a, PAGE, cb);
        else if ("gt".equals(src)) CloudCard.gtListUsers(a, PAGE, cb);
        else CloudCard.listUsers(a, PAGE, cb);
    }

    /** 状态条：0 = 本机已是最新，1 = 刚把云端新的写进本机，2 = 这次没核对上云端。 */
    private void paintStatus(String text, int kind) {
        if (statusView == null) return;
        if (text == null || text.length() == 0) {
            statusView.setVisibility(View.GONE);
            return;
        }
        statusView.setVisibility(View.VISIBLE);
        statusView.setText(text);
        int color = kind == 0 ? p.primary : (kind == 1 ? p.text : 0xFFB8860B);
        if (kind == 2 && p.dark) color = 0xFFE0A94A;
        statusView.setTextColor(color);
    }

    private void render() {
        final java.util.ArrayList<String> needTitle = new java.util.ArrayList<>();
        renderInto(needTitle);
        if (!needTitle.isEmpty() && !titleFetching) fetchTitles(needTitle);
    }

    /** 补查云端称号：目录里没带 ti 的人，单独去 ti 主题问一次（最多六个人，别一次问一页）。
        问过的人记下来，十分钟内不再问，避免「没有称号 → 再查 → 还是没有」无限循环。 */
    private boolean titleFetching = false;
    private static final java.util.HashMap<String, Long> TITLE_TRIED = new java.util.HashMap<>();

    private void fetchTitles(final java.util.ArrayList<String> ids) {
        long now = System.currentTimeMillis();
        java.util.ArrayList<String> todo = new java.util.ArrayList<>();
        for (String id : ids) {
            Long at = TITLE_TRIED.get(id);
            if (at != null && now - at < 10L * 60L * 1000L) continue;
            TITLE_TRIED.put(id, now);
            todo.add(id);
        }
        if (todo.isEmpty()) return;
        ids.clear();
        ids.addAll(todo);
        titleFetching = true;
        new Thread(new Runnable() {
            @Override public void run() {
                final boolean[] got = {false};
                int n = 0;
                for (String id : ids) {
                    if (n++ >= 6) break;
                    try {
                        org.json.JSONObject o = CloudCard.fetchTitle(a, id);
                        if (o == null) continue;
                        org.json.JSONArray tl = o.optJSONArray("tl");
                        if (tl != null && tl.length() == 0) {
                            CloudCard.noteTitle(a, id, "", null);
                            continue;
                        }
                        if (tl != null) CloudCard.noteTitleList(a, id, tl, o.optInt("sel", 0));
                        else CloudCard.noteTitle(a, id, o.optString("t", ""),
                                com.clearblue.furrygamehub.ui.TitleLook.unpack(o.optString("s", "")));
                        got[0] = true;
                    } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PageUsers"); }
                }
                titleFetching = false;
                if (got[0]) {
                    a.runOnUiThread(new Runnable() {
                        @Override public void run() { render(); }
                    });
                }
            }
        }).start();
    }

    /**
     * 同一个人只留一条。
     * 索引分片里同一个人可能在多个桶各留一条（改名重发、早期分桶规则不同），
     * 不按 ID 收一下，列表里就会出现「同一个 ID 出现两三次、名字还各不相同」。
     * 这里保留先出现的（调用方已按上传时间排过序），只做去重、不改顺序。
     */
    private static JSONArray dedupeById(JSONArray in) {
        if (in == null) return new JSONArray();
        java.util.HashSet<String> seen = new java.util.HashSet<String>();
        JSONArray out = new JSONArray();
        for (int i = 0; i < in.length(); i++) {
            JSONObject o = in.optJSONObject(i);
            if (o == null) continue;
            String id = o.optString("id", "");
            if (id.length() == 0 || !seen.add(id)) continue;
            out.put(o);
        }
        return out;
    }

    private void renderInto(java.util.List<String> needTitle) {
        list.removeAllViews();
        pager.removeAllViews();
        if (at < 0 || at >= batches.size()) return;
        JSONArray users = dedupeById(batches.get(at));
        if (users.length() == 0) {
            setHint(L10n.tr(a, "还没有人发布名片", "還沒有人發布名片", "Nobody has published yet"));
            return;
        }
        /* 人数要按「能显示的人」算：注销/已删的号不出现，也不该算进这个数字 */
        int alive = 0;
        for (int i = 0; i < users.length(); i++) {
            JSONObject u = users.optJSONObject(i);
            if (u == null) continue;
            if (u.optInt("kl", 0) == 1 || u.optInt("tomb", 0) == 1 || u.optInt("del", 0) == 1) continue;
            alive++;
        }
        String head = L10n.tr(a, "第 ", "第 ", "Batch ") + (at + 1) + L10n.tr(a, " 批 · 共 ", " 批 · 共 ", "")
                + alive + L10n.tr(a, " 人 · ", " 人 · ", " people · ")
                + ("seen".equals(userSort) ? L10n.tr(a, "按最近来过排", "按最近來過排", "sorted by recently seen")
                : "name".equals(userSort) ? L10n.tr(a, "按名字排", "按名字排", "sorted by name")
                : L10n.tr(a, "每次进来都重新随机", "每次進來都重新隨機", "reshuffled on every visit"));
        setHint(srcNote != null && srcNote.length() > 0 ? head + "\n" + srcNote : head);

        /* 关键词：名字或称号里带这几个字就留下 */
        LinearLayout sbox = panel();
        LinearLayout srow = Ui.row(a);
        srow.setGravity(Gravity.CENTER_VERTICAL);
        final EditText kw = new EditText(a);
        kw.setTextSize(13.5f);
        kw.setTextColor(p.text);
        kw.setHintTextColor(p.textSub);
        kw.setHint(L10n.tr(a, "按名字或称号搜这一批", "按名字或稱號搜這一批", "Filter this batch by name or title"));
        kw.setBackground(null);
        kw.setSingleLine(true);
        kw.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        kw.setText(userQuery);
        kw.setPadding(0, Ui.dp(a, 6), 0, Ui.dp(a, 6));
        kw.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int af) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) {}
            @Override public void afterTextChanged(android.text.Editable e) {
                userQuery = e == null ? "" : e.toString().trim();
                render();
            }
        });
        srow.addView(kw, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView clr = pill(L10n.tr(a, "清空", "清空", "Clear"), false);
        clr.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                kw.setText("");
                userQuery = "";
                render();
            }
        });
        srow.addView(clr);
        sbox.addView(srow);

        /* 排序片：默认随机；想看谁刚来过就切「最近来过」，想按字排就切「名字」 */
        LinearLayout sorts = Ui.row(a);
        sorts.setPadding(0, Ui.dp(a, 8), 0, 0);
        String[][] ss = {{"rand", L10n.tr(a, "随机", "隨機", "Shuffled")},
                {"seen", L10n.tr(a, "最近来过", "最近來過", "Recently seen")},
                {"name", L10n.tr(a, "名字", "名字", "Name")}};
        for (final String[] sv : ss) {
            boolean on = sv[0].equals(userSort);
            TextView c = Ui.tv(a, sv[1], 10.5f, on ? (p.dark ? 0xFF0B1F19 : 0xFFFFFFFF) : p.text, true);
            c.setPadding(Ui.dp(a, 10), Ui.dp(a, 4), Ui.dp(a, 10), Ui.dp(a, 4));
            c.setBackground(Ui.bg(a, on ? p.primary : (p.dark ? 0x33FFFFFF : 0x1A000000), 14f));
            c.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    userSort = sv[0];
                    render();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = Ui.dp(a, 6);
            sorts.addView(c, lp);
        }
        sbox.addView(sorts);
        list.addView(sbox);

        /* 筛选片：人一多就想只看有称号的、只看在线的、只看最近来过的 */
        LinearLayout fr = Ui.row(a);
        fr.setPadding(0, Ui.dp(a, 8), 0, Ui.dp(a, 4));
        String[][] fs = {{"all", L10n.tr(a, "全部", "全部", "All")},
                {"ti", L10n.tr(a, "有称号", "有稱號", "With title")},
                {"on", L10n.tr(a, "在线", "在線", "Online")},
                {"seen", L10n.tr(a, "三天内来过", "三天內來過", "Seen in 3 days")}};
        java.util.List<String[]> flist = new java.util.ArrayList<String[]>();
        for (String[] x : fs) flist.add(x);
        if (com.clearblue.furrygamehub.data.Mgmt.on(a)) {
            flist.add(new String[]{"del", L10n.tr(a, "只看已注销", "只看已註銷", "Revoked only")});
        }
        fs = flist.toArray(new String[0][]);
        for (final String[] f : fs) {
            boolean on = f[0].equals(userFilter);
            TextView c = Ui.tv(a, f[1], 11f, on ? (p.dark ? 0xFF0B1F19 : 0xFFFFFFFF) : p.text, true);
            c.setPadding(Ui.dp(a, 11), Ui.dp(a, 5), Ui.dp(a, 11), Ui.dp(a, 5));
            c.setBackground(Ui.bg(a, on ? p.primary : (p.dark ? 0x33FFFFFF : 0x1A000000), 15f));
            c.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    userFilter = f[0];
                    render();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = Ui.dp(a, 6);
            fr.addView(c, lp);
        }
        list.addView(fr);

        LinearLayout card = panel();
        int shown = 0;

        /* 先筛一遍再排序：关键词命中名字或称号；排序在筛选之后做，换了排序也不会漏人 */
        final String lc = userQuery.toLowerCase(java.util.Locale.ROOT);
        final java.util.List<Integer> picked = new java.util.ArrayList<Integer>();
        for (int i = 0; i < users.length(); i++) {
            JSONObject o = users.optJSONObject(i);
            if (o == null) continue;
            String oid = o.optString("id", "");
            if (oid.length() == 0) continue;
            /* 管理层注销过的号：目录里带 kl 标记，普通用户的列表里不显示（管理层列表照旧可见） */
            boolean deleted = o.optInt("kl", 0) == 1 || o.optInt("tomb", 0) == 1;
            if ("del".equals(userFilter)) {
                /* 管理层用：只看注销掉的号，方便确认该不该去账本里清 */
                if (!deleted) continue;
            } else if (deleted) {
                continue;
            }
            String t0 = com.clearblue.furrygamehub.data.TitleStore.indexTi(o);
            if (t0.length() == 0) t0 = com.clearblue.furrygamehub.data.TitleStore.get(a, oid);
            if (t0.length() == 0) t0 = com.clearblue.furrygamehub.data.TitleStore.remote(a, oid);
            if ("ti".equals(userFilter) && t0.length() == 0) continue;
            if ("on".equals(userFilter) && !com.clearblue.furrygamehub.data.Online.isOnline(a, oid)) continue;
            if ("seen".equals(userFilter)) {
                long seen = com.clearblue.furrygamehub.data.Online.lastSeen(a, oid);
                if (seen <= 0L || System.currentTimeMillis() - seen > 3L * 86400000L) continue;
            }
            if (lc.length() > 0) {
                String nm = o.optString("n", "");
                if (nm.toLowerCase(java.util.Locale.ROOT).indexOf(lc) < 0 && t0.toLowerCase(java.util.Locale.ROOT).indexOf(lc) < 0) continue;
            }
            picked.add(i);
        }
        if ("seen".equals(userSort)) {
            java.util.Collections.sort(picked, new java.util.Comparator<Integer>() {
                @Override public int compare(Integer x, Integer y) {
                    JSONObject ox = users.optJSONObject(x), oy = users.optJSONObject(y);
                    long sx = ox == null ? 0 : com.clearblue.furrygamehub.data.Online.lastSeen(a, ox.optString("id", ""));
                    long sy = oy == null ? 0 : com.clearblue.furrygamehub.data.Online.lastSeen(a, oy.optString("id", ""));
                    return sy == sx ? 0 : (sy > sx ? 1 : -1);
                }
            });
        } else if ("name".equals(userSort)) {
            java.util.Collections.sort(picked, new java.util.Comparator<Integer>() {
                @Override public int compare(Integer x, Integer y) {
                    JSONObject ox = users.optJSONObject(x), oy = users.optJSONObject(y);
                    String nx = ox == null ? "" : ox.optString("n", "");
                    String ny = oy == null ? "" : oy.optString("n", "");
                    return nx.compareToIgnoreCase(ny);
                }
            });
        }
        for (int pi = 0; pi < picked.size(); pi++) {
            int i = picked.get(pi);
            JSONObject o = users.optJSONObject(i);
            if (o == null) continue;
            final String id = o.optString("id", "");
            if (id.length() == 0) continue;
            shown++;
            CloudCard.noteRepo(a, o);
            String name = o.optString("n", "");
            if (name.length() == 0 || name.equals(id)) name = id;

            LinearLayout r = Ui.row(a);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(0, Ui.dp(a, 9), 0, Ui.dp(a, 9));

            int px = Ui.dp(a, 50);
            ImageView av = new ImageView(a);
            Bitmap bmp = decode(o.optString("a", ""));
            /* 称号自带一套花色：色块底、文字色、右下角圆标、头像框那一圈。本机发的优先，
               其次是云端那条，最后是对方名片里带出来的。 */
            String mine = com.clearblue.furrygamehub.data.TitleStore.get(a, id);
            String ti;
            int[] look;
            boolean self = id.equals(com.clearblue.furrygamehub.data.ProfileStore.id(a));
            String cloudTi = com.clearblue.furrygamehub.data.TitleStore.indexTi(o);
            if (!self) {
                /* 别人的称号只认云端目录：目录里有 ti 就用（空＝已撤销），目录里根本没这个字段就
                   先不显示、去云端单独问一次。绝不能拿本机留下的旧授予记录盖在上面，
                   否则管理层撤销了、本机还在显示，就是「撤不掉」。 */
                if (o.has("ti")) {
                    ti = cloudTi;
                    String ts = o.optString("ts", "");
                    if (ts.length() > 0) look = com.clearblue.furrygamehub.ui.TitleLook.unpack(ts);
                    else if (ti.length() > 0
                            && com.clearblue.furrygamehub.data.TitleStore.remote(a, id).length() > 0)
                        look = com.clearblue.furrygamehub.data.TitleStore.remoteStyle(a, id);
                    else look = com.clearblue.furrygamehub.ui.TitleLook.defaults();
                    if (ti.length() > 0) {
                        com.clearblue.furrygamehub.data.TitleStore.setRemote(a, id, ti, look);
                    } else {
                        com.clearblue.furrygamehub.data.TitleStore.forget(a, id);
                    }
                } else {
                    ti = "";
                    look = com.clearblue.furrygamehub.ui.TitleLook.plain();
                }
            } else if (mine.length() > 0) {
                ti = mine;
                look = com.clearblue.furrygamehub.data.TitleStore.style(a, id);
            } else if (com.clearblue.furrygamehub.data.TitleStore.remote(a, id).length() > 0) {
                ti = com.clearblue.furrygamehub.data.TitleStore.remote(a, id);
                look = com.clearblue.furrygamehub.data.TitleStore.remoteStyle(a, id);
            } else if (com.clearblue.furrygamehub.data.TitleStore.indexTi(o).length() > 0) {
                ti = com.clearblue.furrygamehub.data.TitleStore.indexTi(o);
                look = com.clearblue.furrygamehub.ui.TitleLook.unpack(o.optString("ts", ""));
            } else {
                ti = "";
                look = com.clearblue.furrygamehub.ui.TitleLook.plain();
            }
            if (ti.length() == 0) {
                look = com.clearblue.furrygamehub.ui.TitleLook.plain();
                if (needTitle != null && !needTitle.contains(id)) needTitle.add(id);
            }
            Bitmap base = bmp != null ? bmp : DefaultAvatar.bitmap(px, DefaultAvatar.tintFor(id));
            av.setImageBitmap(com.clearblue.furrygamehub.ui.TitleLook.avatar(base, px, look,
                    ti.length() > 0));
            r.addView(av, new LinearLayout.LayoutParams(px, px));
            r.addView(Ui.hspacer(a, 12));

            LinearLayout box = Ui.col(a);
            final String shownName = name;
            final LinearLayout nameRow = Ui.row(a);
            nameRow.setGravity(Gravity.CENTER_VERTICAL);
            /* 绿点=五分钟内有过心跳，灰点=掉线，每五分钟刷新一次 */
            View dot = com.clearblue.furrygamehub.data.Online.dot(a,
                    com.clearblue.furrygamehub.data.Online.isOnline(a, id));
            nameRow.addView(dot);
            nameRow.addView(Ui.hspacer(a, 5));
            TextView n = Ui.tv(a, name, 15, p.text, true);
            n.setSingleLine(true);
            n.setEllipsize(TextUtils.TruncateAt.END);
            if (GlassStyle.on(a)) GlassPages.legible(a, p, n);
            CopyHint.attach(a, p, n, true);
            n.setMaxWidth((int) (a.getResources().getDisplayMetrics().widthPixels * 0.52f));
            nameRow.addView(n, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            if (ti.length() > 0) {
                nameRow.addView(Ui.hspacer(a, 6));
                nameRow.addView(com.clearblue.furrygamehub.ui.TitleLook.chip(a, p, ti, look));
            }
            box.addView(nameRow);
            /* 窄屏上名称放不下时，ID 单独占下一行、小一号、灰色，长按也能复制 */
            boolean narrow = getResources().getDisplayMetrics().widthPixels < Ui.dp(a, 360);
            String when = dateOf(o.optLong("at", 0L));
            String tag = when.length() == 0 ? id : id + " · " + when;
            TextView sub = Ui.tv(a, narrow ? tag
                            : tag + L10n.tr(a, " · 点击查看名片", " · 點擊查看名片", " · tap to open"),
                    narrow ? 10.5f : 11.5f, p.textSub);
            sub.setSingleLine(true);
            sub.setEllipsize(TextUtils.TruncateAt.END);
            sub.setPadding(0, Ui.dp(a, narrow ? 2 : 3), 0, 0);
            if (GlassStyle.on(a)) GlassPages.legible(a, p, sub);
            CopyHint.attach(a, p, sub, false);
            box.addView(sub);
            r.addView(box, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            r.setClickable(true);
            Ui.glassPress(a, r);
            r.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { CloudCardActivity.open(a, id); }
            });
            /* 长按：复制这个人的 ID，发称号或者报问题时不用手抄 */
            r.setLongClickable(true);
            r.setOnLongClickListener(new View.OnLongClickListener() {
                @Override public boolean onLongClick(View v) {
                    try {
                        android.content.ClipboardManager cm = (android.content.ClipboardManager)
                                a.getSystemService(android.content.Context.CLIPBOARD_SERVICE);
                        cm.setPrimaryClip(android.content.ClipData.newPlainText("FGH ID", id));
                        Toast.makeText(a, L10n.tr(a, "已复制 ID：", "已複製 ID：", "ID copied: ") + id,
                                Toast.LENGTH_SHORT).show();
                    } catch (Throwable t) {
                        Toast.makeText(a, L10n.tr(a, "复制失败，长按没生效", "複製失敗，長按沒生效",
                                "Copy failed"), Toast.LENGTH_SHORT).show();
                    }
                    return true;
                }
            });
            card.addView(r);
            if (i < users.length() - 1) {
                View line = new View(a);
                line.setBackgroundColor(p.divider);
                card.addView(line, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Ui.dp(a, 0.8f))));
            }
        }
        if (shown == 0) {
            /* 「在线」这一档靠云端心跳：云端一台都连不上时它必然是空的，
               与其让人以为「没人用」，不如说清为什么空、该怎么看。 */
            boolean onlineFilter = "on".equals(userFilter)
                    && !com.clearblue.furrygamehub.data.Online.reachable();
            card.addView(Ui.tv(a, onlineFilter
                            ? L10n.tr(a, "「在线」要云端通道才算得出来：现在云端没通，所以这里是空的。"
                                    + "想看谁最近来过，切到「三天内来过」就行。",
                                    "「在線」要雲端通道才算得出來：現在雲端沒通，所以這裡是空的。"
                                    + "想看誰最近來過，切到「三天內來過」就行。",
                                    "Online needs the cloud channel; it is unreachable right now, so this "
                                    + "list is empty. Use \"Seen in 3 days\" instead.")
                            : L10n.tr(a, "这一批里没有符合筛选的人，换一页或者切回「全部」。",
                                    "這一批裡沒有符合篩選的人，換一頁或者切回「全部」。",
                                    "nobody in this batch matches the filter; try another page or switch back to All."),
                    11.5f, p.textSub));
        }
        list.addView(card);
        paintPager();
    }

    /** hint 统一入口：文字写进去，转圈只在这行确实在等的时候转。 */
    private void setHint(CharSequence text) {
        if (hint == null) return;
        hint.setText(text);
        String t = text == null ? "" : text.toString();
        boolean busy = t.contains("正在") || t.contains("Loading");
        if (hintSpin != null) hintSpin.setVisibility(busy ? View.VISIBLE : View.GONE);
    }

    /**
     * 分页条：页码、手动输入第几页、上一页/下一页。
     * 只有一页时（这一批不足 50 人）输入框和翻页都禁用；
     * 正在加载时按钮置灰、点了不响应，避免连点堆请求、也避免翻出还没到的那一页。
     */
    private void paintPager() {
        pager.removeAllViews();
        int pages = batches.size();
        int cur = Math.max(1, at + 1);
        int people = (at >= 0 && at < pages) ? batches.get(at).length() : 0;
        boolean single = pages <= 1 && exhausted;
        String info;
        if (single) {
            info = L10n.tr(a, "共 ", "共 ", "Total ") + people
                    + L10n.tr(a, " 人 · 只有 1 页", " 人 · 只有 1 頁", " people · 1 page only");
        } else {
            info = L10n.tr(a, "第 ", "第 ", "Page ") + cur + L10n.tr(a, " 页 · ", " 頁 · ", " · ")
                    + people + L10n.tr(a, " 人", " 人", " people");
        }
        TextView infoView = Ui.tv(a, info, 12, p.textSub);
        if (GlassStyle.on(a)) GlassPages.legible(a, p, infoView);
        pager.addView(infoView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        // 手动输入第几页
        pageBox = new EditText(a);
        pageBox.setTextSize(12.5f);
        pageBox.setTextColor(p.text);
        pageBox.setHintTextColor(p.textSub);
        pageBox.setHint(L10n.tr(a, "页", "頁", "#"));
        pageBox.setGravity(Gravity.CENTER);
        pageBox.setSingleLine(true);
        pageBox.setInputType(InputType.TYPE_CLASS_NUMBER);
        pageBox.setBackground(Ui.bg(a, p.dark ? 0x22FFFFFF : 0x14000000, 12));
        int hp = Ui.dp(a, 7);
        pageBox.setPadding(hp, hp, hp, hp);
        pageBox.setText(String.valueOf(cur));
        boolean inputOn = !single;
        pageBox.setEnabled(inputOn);
        pageBox.setAlpha(inputOn ? 1f : 0.45f);
        pager.addView(pageBox, new LinearLayout.LayoutParams(Ui.dp(a, 52), ViewGroup.LayoutParams.WRAP_CONTENT));
        pager.addView(Ui.hspacer(a, 6));

        TextView go = pill(L10n.tr(a, "去", "去", "Go"), false);
        go.setAlpha(inputOn ? 1f : 0.45f);
        go.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (loading || pageBox == null) return;
                int n;
                try { n = Integer.parseInt(pageBox.getText().toString().trim()); } catch (Throwable t) { n = -1; }
                if (n < 1) {
                    Toast.makeText(a, L10n.tr(a, "输入页码", "輸入頁碼", "Enter a page"), Toast.LENGTH_SHORT).show();
                    return;
                }
                if (n <= batches.size()) {
                    at = n - 1;
                    render();
                } else if (exhausted) {
                    Toast.makeText(a, L10n.tr(a, "只有 ", "只有 ", "Only ") + batches.size()
                            + L10n.tr(a, " 页", " 頁", " pages"), Toast.LENGTH_SHORT).show();
                    pageBox.setText(String.valueOf(at + 1));
                } else {
                    Toast.makeText(a, L10n.tr(a, "还没翻到第 ", "還沒翻到第 ", "Page ") + n
                            + L10n.tr(a, " 页，先用「下一页」往后翻", " 頁，先用「下一頁」往後翻",
                            " is not loaded yet; use Next first"), Toast.LENGTH_SHORT).show();
                }
            }
        });
        pager.addView(go);
        pager.addView(Ui.hspacer(a, 8));

        if (at > 0) {
            TextView prev = pill(L10n.tr(a, "上一页", "上一頁", "Prev"), false);
            if (loading) { prev.setAlpha(0.45f); }
            else prev.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (loading || at <= 0) return;
                    at--;
                    render();
                }
            });
            pager.addView(prev);
            pager.addView(Ui.hspacer(a, 8));
        }

        boolean canNext = !exhausted || at + 1 < pages;
        if (canNext) {
            TextView next = pill(L10n.tr(a, "下一页", "下一頁", "Next"), true);
            if (loading) { next.setAlpha(0.45f); }
            else next.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (loading) return;
                    if (at + 1 < batches.size()) { at++; render(); }
                    else load();
                }
            });
            pager.addView(next);
        }
    }

    // ------------------------------------------------------------------ 小工具

    private LinearLayout panel() {
        LinearLayout c = Ui.col(a);
        c.setPadding(Ui.dp(a, 14), Ui.dp(a, 12), Ui.dp(a, 14), Ui.dp(a, 12));
        c.setBackground(Ui.panelBg(a, p, 16f));
        return c;
    }

    private TextView label(String text) {
        TextView t = Ui.tv(a, text, 11.5f, p.textSub);
        if (GlassStyle.on(a)) GlassPages.legible(a, p, t);
        return t;
    }

    private TextView pill(String text, boolean primary) {
        TextView t = Ui.tv(a, text, 12.5f, primary ? (p.dark ? 0xFF0B1F19 : 0xFFFFFFFF) : p.textSub, true);
        t.setSingleLine(true);
        t.setEllipsize(null);
        t.setMinHeight(Ui.dp(a, 32));
        t.setPadding(Ui.dp(a, 14), Ui.dp(a, 8), Ui.dp(a, 14), Ui.dp(a, 8));
        t.setBackground(Ui.bg(a, primary ? p.primary : (p.dark ? 0x22FFFFFF : 0x14000000), 20f));
        return t;
    }

    /** 上传日期：只显示到天，别人一眼能看出这条是不是最新的。 */
    private String dateOf(long at) {
        if (at <= 0L) return "";
        java.util.Calendar cal = java.util.Calendar.getInstance();
        cal.setTimeInMillis(at);
        String m = String.valueOf(cal.get(java.util.Calendar.MONTH) + 1);
        String d = String.valueOf(cal.get(java.util.Calendar.DAY_OF_MONTH));
        return cal.get(java.util.Calendar.YEAR) + "-"
                + (m.length() < 2 ? "0" + m : m) + "-" + (d.length() < 2 ? "0" + d : d);
    }

    private Bitmap decode(String b64) {
        if (b64 == null || b64.length() == 0) return null;
        try {
            byte[] raw = Base64.decode(b64, Base64.NO_WRAP);
            return BitmapFactory.decodeByteArray(raw, 0, raw.length);
        } catch (Throwable t) {
            return null;
        }
    }

    private Bitmap circle(Bitmap src, int sizePx) {
        if (src == null) return null;
        Bitmap out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        android.graphics.BitmapShader shader = new android.graphics.BitmapShader(
                src, android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP);
        float scale = sizePx / (float) Math.min(src.getWidth(), src.getHeight());
        android.graphics.Matrix m = new android.graphics.Matrix();
        m.postScale(scale, scale);
        m.postTranslate((sizePx - src.getWidth() * scale) / 2f, (sizePx - src.getHeight() * scale) / 2f);
        shader.setLocalMatrix(m);
        paint.setShader(shader);
        c.drawCircle(sizePx / 2f, sizePx / 2f, sizePx / 2f, paint);
        return out;
    }
}
