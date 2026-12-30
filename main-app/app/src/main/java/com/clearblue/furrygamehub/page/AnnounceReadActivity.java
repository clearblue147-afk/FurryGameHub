package com.clearblue.furrygamehub.page;

import com.clearblue.furrygamehub.R;
import com.clearblue.furrygamehub.L10n;
import com.clearblue.furrygamehub.LocaleHelper;
import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.List;

/**
 * 已读记录（管理层）：挑一条公告，看是谁读的、什么时候读的、回执原文长什么样；
 * 每条记录能单独「重发」（补推那份回执）或「删除」（清掉这个人的已读）。
 *
 * 已读按用户 ID 全局去重，同一台设备在多台 broker 上留下的重复回执只算一条。
 */
public class AnnounceReadActivity extends Activity {

    public static void open(Activity from) {
        from.startActivity(new Intent(from, AnnounceReadActivity.class));
    }

    private Palette p;
    private boolean glass;
    private BounceScrollView scroll;
    private GlassParallax parallax;
    private LinearLayout col;
    private LinearLayout chipsRow;
    private LinearLayout headBox;
    /** 已读记录按版本筛选：空 = 全部，否则是版本号字符串。 */
    private String verFilter = "";
    /** 按人搜：ID 或名字里带这几个字就留下。 */
    private String whoQuery = "";
    private LinearLayout listBox;
    private Spin spin;
    private TextView state;

    private JSONArray picks = new JSONArray();
    private String pickedId = "";
    private JSONObject picked;
    private List<JSONObject> reads;

    @Override protected void onCreate(Bundle state0) {
        super.onCreate(state0);
        try { AppLog.init(getApplicationContext()); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "AnnounceReadActivity"); }
        applyTheme();
        p = Palette.of(this);
        LayoutCfg cfg = LayoutCfg.compute(this);
        Ui.setScale(cfg.textScale * LocaleHelper.fontFactor(this));
        setContentView(build());
        com.clearblue.furrygamehub.ui.GlassLayer.attach(this);
        loadPicks();
        load();
    }

    @Override public void onConfigurationChanged(android.content.res.Configuration nc) {
        super.onConfigurationChanged(nc);
        try { recreate(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "AnnounceReadActivity"); }
    }

    @Override protected void onResume() {
        super.onResume();
        if (parallax != null) parallax.start();
        if (glass && scroll != null) {
            GlassWallpaperView.resync(this);
            GlassPageCapture.resumePage(this, scroll);
        }
    }

    @Override protected void onPause() {
        if (parallax != null) parallax.stop();
        if (glass) GlassPageCapture.setActive(false);
        super.onPause();
    }

    private void applyTheme() {
        String t = LocaleHelper.theme(this);
        boolean dark;
        if ("dark".equals(t)) dark = true;
        else if ("light".equals(t)) dark = false;
        else dark = Palette.systemDark(this);
        setTheme(dark ? R.style.Theme_FGH_Dark : R.style.Theme_FGH_Light);
    }

    private String tr(String zh, String tw, String en) {
        return L10n.tr(this, zh, tw, en);
    }

    private View build() {
        glass = GlassStyle.on(this);
        FrameLayout root = new FrameLayout(this);
        if (!SpringStyle.paintPaper(this, root)) root.setBackgroundColor(p.bg);
        if (glass) {
            FrameLayout backdrop = new FrameLayout(this);
            backdrop.setClipChildren(false);
            backdrop.addView(new GlassWallpaperView(this, WallpaperStore.resolve(this)),
                    new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT));
            backdrop.addView(new GlassSheenView(this),
                    new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT));
            root.addView(backdrop, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            parallax = new GlassParallax(this, backdrop);
        } else {
            parallax = null;
        }

        scroll = new BounceScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setVerticalScrollBarEnabled(false);
        col = Ui.col(this);
        int pad = Ui.dp(this, glass ? 18 : 22);
        col.setPadding(pad + SystemBars.left(), Ui.dp(this, glass ? 14 : 18) + SystemBars.top(),
                pad + SystemBars.right(), Ui.dp(this, 28) + SystemBars.bottom());

        TextView back = Ui.tv(this, "← " + tr("返回", "返回", "Back"), 13, p.textSub);
        back.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 10));
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        if (glass) GlassPages.legible(this, p, back);
        col.addView(back);

        TextView bigTitle = Ui.tv(this, tr("已读记录", "已讀記錄", "Read records"), 24, p.text, true);
        if (glass) GlassPages.legible(this, p, bigTitle);
        col.addView(bigTitle);

        TextView note = Ui.tv(this, tr("按用户 ID 去重，一条公告只算一个人一次；每条可以单独重发或删除。",
                        "按使用者 ID 去重，一條公告只算一個人一次；每條可以單獨重發或刪除。",
                        "Deduplicated by user ID: one person counts once per notice. Each record can be re-sent or deleted."),
                12, p.textSub);
        note.setLineSpacing(Ui.dp(this, 3), 1f);
        note.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 10));
        if (glass) GlassPages.legible(this, p, note);
        col.addView(note);

        LinearLayout tool = Ui.row(this);
        tool.setGravity(Gravity.CENTER_VERTICAL);
        TextView refresh = pill(tr("重新拉取", "重新拉取", "Fetch again"), true);
        refresh.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { load(); }
        });
        tool.addView(refresh);
        col.addView(tool);

        LinearLayout stat = Ui.row(this);
        stat.setGravity(Gravity.CENTER_VERTICAL);
        stat.setPadding(0, Ui.dp(this, 10), 0, 0);
        spin = new Spin(this, Spin.colorOf(this, p), 2.2f);
        spin.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 14), Ui.dp(this, 14)));
        spin.setVisibility(View.GONE);
        stat.addView(spin);
        state = Ui.tv(this, "", 11.5f, p.textSub);
        state.setPadding(Ui.dp(this, 8), 0, 0, 0);
        stat.addView(state, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(stat);

        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        chipsRow = Ui.row(this);
        hs.addView(chipsRow);
        col.addView(hs);

        headBox = Ui.col(this);
        col.addView(headBox);
        listBox = Ui.col(this);
        col.addView(listBox);

        scroll.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return root;
    }

    /** 可选公告：本机记录里有的都能查，新的在前。 */
    private void loadPicks() {
        picks = new JSONArray();
        JSONArray arr = Announce.inbox(this);
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o != null) picks.put(o);
        }
        chipsRow.removeAllViews();
        if (picks.length() == 0) {
            chipsRow.addView(Ui.tv(this, tr("本机还没有公告记录", "本機還沒有公告記錄", "No notices on this device"),
                    11.5f, p.textSub));
            return;
        }
        if (pickedId.length() == 0) pickedId = picks.optJSONObject(0).optString("id", "");
        for (int i = 0; i < picks.length() && i < 20; i++) {
            JSONObject o = picks.optJSONObject(i);
            if (o == null) continue;
            String id = o.optString("id", "");
            String t = o.optString("t", "");
            if (t.length() == 0) t = tr("无标题公告", "無標題公告", "Untitled");
            if (t.length() > 12) t = t.substring(0, 12) + "…";
            final String fid = id;
            TextView chip = pill(t, id.equals(pickedId));
            chip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    pickedId = fid;
                    picked = null;
                    loadPicks();
                    load();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = Ui.dp(this, 6);
            chipsRow.addView(chip, lp);
        }
    }

    private void load() {
        if (spin != null) spin.setVisibility(View.VISIBLE);
        if (state != null) state.setText(tr("正在汇总云端已读回执…", "正在彙整雲端已讀回執…", "Collecting read receipts…"));
        new Thread(new Runnable() {
            @Override public void run() {
                final JSONObject ann = Announce.fetch(AnnounceReadActivity.this);
                String id = pickedId;
                if (id.length() == 0 && ann != null) id = ann.optString("id", "");
                if (id.length() == 0) id = Announce.seenId(AnnounceReadActivity.this);
                final JSONObject target = (ann != null && id.equals(ann.optString("id", "")))
                        ? ann : findLocal(id);
                final List<JSONObject> got = Announce.reads(AnnounceReadActivity.this, id);
                final String fid = id;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        pickedId = fid;
                        picked = target;
                        reads = got;
                        if (spin != null) spin.setVisibility(View.GONE);
                        render();
                    }
                });
            }
        }).start();
    }

    private JSONObject findLocal(String id) {
        JSONArray arr = Announce.inbox(this);
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o != null && id.equals(o.optString("id", ""))) return o;
        }
        return null;
    }

    private void render() {
        headBox.removeAllViews();
        listBox.removeAllViews();
        if (picked == null) {
            state.setText(tr("选一条公告看看", "選一條公告看看", "Pick a notice"));
            LinearLayout box = card();
            box.addView(Ui.tv(this, tr("本机没有这条公告的记录，也没从云端拉到。",
                    "本機沒有這條公告的記錄，也沒從雲端拉到。",
                    "No record of this notice here, and the cloud did not return it."), 12.5f, p.textSub));
            headBox.addView(box);
            return;
        }
        String title = picked.optString("t", "");
        if (title.length() == 0) title = tr("（无标题）", "（無標題）", "(no title)");
        LinearLayout head = card();
        head.addView(Ui.tv(this, title, 16, p.text, true));
        head.addView(Ui.tv(this, When.stamp(picked.optLong("at", 0L)), 11, p.textSub));
        String win = Announce.windowText(this, picked) + " · " + Announce.audienceText(this, picked);
        if (win.length() > 0) head.addView(Ui.tv(this, win, 11, p.textSub));
        String b = picked.optString("b", "");
        if (b.length() > 0) {
            TextView body = Ui.tv(this, b, 13, p.text);
            body.setLineSpacing(Ui.dp(this, 3), 1f);
            body.setPadding(0, Ui.dp(this, 8), 0, 0);
            head.addView(body);
        }
        int n = reads == null ? 0 : reads.size();
        TextView cnt = Ui.tv(this, tr("已读 " + n + " 人", "已讀 " + n + " 人", n + " read"),
                13, p.primary, true);
        cnt.setPadding(0, Ui.dp(this, 10), 0, 0);
        head.addView(cnt);
        /* 按版本分组：哪一版的人读了、哪一版一条回执都没有，直接能看出来 */
        if (n > 0) {
            java.util.LinkedHashMap<String, Integer> byVer = new java.util.LinkedHashMap<String, Integer>();
            for (JSONObject r : reads) {
                int v = r == null ? 0 : r.optInt("ver", 0);
                String key = v > 0 ? String.valueOf(v) : tr("版本未知", "版本未知", "unknown");
                Integer had = byVer.get(key);
                byVer.put(key, had == null ? 1 : had + 1);
            }
            StringBuilder sb = new StringBuilder();
            for (java.util.Map.Entry<String, Integer> e : byVer.entrySet()) {
                if (sb.length() > 0) sb.append(tr(" · ", " · ", " · "));
                sb.append(e.getKey()).append(" × ").append(e.getValue());
            }
            TextView vers = Ui.tv(this, tr("按版本：", "按版本：", "By build: ") + sb, 11.5f, p.textSub);
            vers.setPadding(0, Ui.dp(this, 6), 0, 0);
            head.addView(vers);
        }
        headBox.addView(head);
        state.setText(tr("共 " + n + " 条已读回执", "共 " + n + " 條已讀回執", n + " receipts"));

        if (n == 0) {
            LinearLayout box = card();
            box.addView(Ui.tv(this, tr("还没有人读这条公告。", "還沒有人讀這條公告。", "Nobody has read this notice yet."),
                    12.5f, p.textSub));
            listBox.addView(box);
            return;
        }
        /* 按版本筛选：点一下只看那一版的回执，不用在长列表里找 */
        java.util.LinkedHashMap<String, Integer> vers = new java.util.LinkedHashMap<String, Integer>();
        for (JSONObject r : reads) {
            int v = r == null ? 0 : r.optInt("ver", 0);
            String key = v > 0 ? String.valueOf(v) : tr("版本未知", "版本未知", "unknown");
            Integer had = vers.get(key);
            vers.put(key, had == null ? 1 : had + 1);
        }
        if (vers.size() > 1) {
            android.widget.HorizontalScrollView fhs = new android.widget.HorizontalScrollView(this);
            fhs.setHorizontalScrollBarEnabled(false);
            LinearLayout fr = Ui.row(this);
            TextView allChip = pill(tr("全部 " + n, "全部 " + n, "All " + n), verFilter.length() == 0);
            allChip.setTextSize(11f);
            allChip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { verFilter = ""; render(); }
            });
            fr.addView(allChip);
            for (java.util.Map.Entry<String, Integer> e : vers.entrySet()) {
                final String key = e.getKey();
                TextView c = pill(key + " × " + e.getValue(), key.equals(verFilter));
                c.setTextSize(11f);
                c.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { verFilter = key; render(); }
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.leftMargin = Ui.dp(this, 6);
                fr.addView(c, lp);
            }
            fhs.addView(fr);
            listBox.addView(fhs);
        }
        /* 按人搜：一个公告读的人多时，找人读没读比翻列表快 */
        LinearLayout srow = Ui.row(this);
        srow.setGravity(Gravity.CENTER_VERTICAL);
        srow.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 4));
        final android.widget.EditText kw = new android.widget.EditText(this);
        kw.setTextSize(13f);
        kw.setTextColor(p.text);
        kw.setHintTextColor(p.textSub);
        kw.setHint(tr("搜 ID 或名字", "搜 ID 或名字", "Search ID or name"));
        kw.setBackground(null);
        kw.setSingleLine(true);
        kw.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        kw.setText(whoQuery);
        kw.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
        kw.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int af) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) {}
            @Override public void afterTextChanged(android.text.Editable e) {
                whoQuery = e == null ? "" : e.toString().trim();
                render();
            }
        });
        srow.addView(kw, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView wipe = pill(tr("清空", "清空", "Clear"), false);
        wipe.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { kw.setText(""); whoQuery = ""; render(); }
        });
        srow.addView(wipe);
        listBox.addView(srow);

        int shown = 0;
        String q = whoQuery.toLowerCase(java.util.Locale.ROOT);
        for (final JSONObject o : reads) {
            int v = o == null ? 0 : o.optInt("ver", 0);
            String key = v > 0 ? String.valueOf(v) : tr("版本未知", "版本未知", "unknown");
            if (verFilter.length() > 0 && !key.equals(verFilter)) continue;
            if (q.length() > 0) {
                String hay = (o.optString("u", "") + " " + o.optString("n", "")).toLowerCase(java.util.Locale.ROOT);
                if (hay.indexOf(q) < 0) continue;
            }
            listBox.addView(rowOf(o));
            shown++;
        }
        if (shown == 0 && q.length() > 0) {
            listBox.addView(Ui.tv(this, tr("没有匹配的人；换个字或清空再看。", "沒有符合的人；換個字或清空再看。",
                            "Nobody matches; try another word or clear it."), 11.5f, p.textSub));
        }
    }

    private LinearLayout rowOf(final JSONObject o) {
        LinearLayout box = card();
        String name = o.optString("n", "");
        String uid = o.optString("u", "");
        if (name.length() == 0) name = uid;
        LinearLayout top = Ui.row(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView who = Ui.tv(this, name, 14.5f, p.text, true);
        top.addView(who, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        box.addView(top);
        int rv = o.optInt("ver", 0);
        String rvn = o.optString("vn", "");
        box.addView(Ui.tv(this, uid + (rv > 0 ? " · " + tr("版本 ", "版本 ", "build ") + rv
                + (rvn.length() > 0 ? "（" + rvn + "）" : "") : ""), 10.5f, p.textSub));
        box.addView(Ui.tv(this, When.stamp(o.optLong("at", 0L)), 11, p.textSub));

        LinearLayout acts = Ui.row(this);
        acts.setGravity(Gravity.CENTER_VERTICAL);
        acts.setPadding(0, Ui.dp(this, 8), 0, 0);
        TextView again = pill(tr("重发回执", "重發回執", "Re-send"), false);
        again.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (spin != null) spin.setVisibility(View.VISIBLE);
                state.setText(tr("正在重发这条回执…", "正在重發這條回執…", "Re-sending this receipt…"));
                Announce.republishRead(AnnounceReadActivity.this, o, new CloudCard.Done() {
                    @Override public void ok(final String m) {
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                if (spin != null) spin.setVisibility(View.GONE);
                                Toast.makeText(AnnounceReadActivity.this, m, Toast.LENGTH_SHORT).show();
                                load();
                            }
                        });
                    }
                    @Override public void fail(final String m) {
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                if (spin != null) spin.setVisibility(View.GONE);
                                Toast.makeText(AnnounceReadActivity.this, m, Toast.LENGTH_SHORT).show();
                            }
                        });
                    }
                });
            }
        });
        acts.addView(again);
        acts.addView(Ui.hspacer(this, 8));
        TextView del = pill(tr("删除这条", "刪除這條", "Delete"), false);
        del.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                final android.app.Dialog[] hold = new android.app.Dialog[1];
                LinearLayout sheet = Sheet.body(AnnounceReadActivity.this, p);
                sheet.addView(Sheet.title(AnnounceReadActivity.this, p, tr("删除这条已读", "刪除這條已讀", "Delete this receipt")));
                sheet.addView(Sheet.note(AnnounceReadActivity.this, p, tr("会把这个人的已读回执从每台云端删掉，已读人数随之减少；公告本身不受影响。",
                        "會把這個人的已讀回執從每台雲端刪掉，已讀人數隨之減少；公告本身不受影響。",
                        "Removes this person's receipt from every broker; the notice itself is untouched.")));
                TextView ok = Ui.tv(AnnounceReadActivity.this, tr("确认删除", "確認刪除", "Delete"),
                        13.5f, p.dark ? 0xFF07130F : 0xFFFFFFFF, true);
                ok.setGravity(Gravity.CENTER);
                ok.setPadding(0, Ui.dp(AnnounceReadActivity.this, 12), 0, Ui.dp(AnnounceReadActivity.this, 12));
                ok.setBackground(Ui.bg(AnnounceReadActivity.this, p.primary, 12));
                sheet.addView(ok);
                TextView cancel = Ui.tv(AnnounceReadActivity.this, tr("先不删", "先不刪", "Cancel"),
                        13, p.textSub, true);
                cancel.setGravity(Gravity.CENTER);
                cancel.setPadding(0, Ui.dp(AnnounceReadActivity.this, 12), 0, Ui.dp(AnnounceReadActivity.this, 12));
                sheet.addView(cancel);
                final android.app.Dialog d = Sheet.show(AnnounceReadActivity.this, p, sheet);
                hold[0] = d;
                cancel.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { if (d != null) d.dismiss(); }
                });
                ok.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        if (d != null) d.dismiss();
                        if (spin != null) spin.setVisibility(View.VISIBLE);
                        state.setText(tr("正在删除…", "正在刪除…", "Deleting…"));
                        Announce.deleteRead(AnnounceReadActivity.this, o.optString("u", ""), new CloudCard.Done() {
                            @Override public void ok(final String m) {
                                runOnUiThread(new Runnable() {
                                    @Override public void run() {
                                        if (spin != null) spin.setVisibility(View.GONE);
                                        Toast.makeText(AnnounceReadActivity.this, m, Toast.LENGTH_SHORT).show();
                                        load();
                                    }
                                });
                            }
                            @Override public void fail(final String m) {
                                runOnUiThread(new Runnable() {
                                    @Override public void run() {
                                        if (spin != null) spin.setVisibility(View.GONE);
                                        Toast.makeText(AnnounceReadActivity.this, m, Toast.LENGTH_SHORT).show();
                                    }
                                });
                            }
                        });
                    }
                });
            }
        });
        acts.addView(del);
        box.addView(acts);
        return box;
    }

    private LinearLayout card() {
        LinearLayout c = Ui.col(this);
        c.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        if (glass) c.setBackground(GlassStyle.panel(this, 16f));
        else if (SpringStyle.on(this)) c.setBackground(SpringStyle.panel(this, 16f));
        else c.setBackground(Ui.bg(this, p.surface, 16));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(this, 10);
        c.setLayoutParams(lp);
        return c;
    }

    private TextView pill(String text, boolean primary) {
        TextView t = Ui.tv(this, text, 12.5f,
                primary ? (p.dark ? 0xFF07130F : 0xFFFFFFFF) : p.text, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(Ui.dp(this, 13), Ui.dp(this, 7), Ui.dp(this, 13), Ui.dp(this, 7));
        t.setBackground(Ui.bg(this, primary ? p.primary : p.surfaceAlt, 12));
        return t;
    }
}
