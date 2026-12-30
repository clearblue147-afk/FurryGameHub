package com.clearblue.furrygamehub.page;

import com.clearblue.furrygamehub.core.Bg;

import com.clearblue.furrygamehub.L10n;
import com.clearblue.furrygamehub.data.AppDb;
import com.clearblue.furrygamehub.data.CloudCard;
import com.clearblue.furrygamehub.data.Col;
import com.clearblue.furrygamehub.data.DataStore;
import com.clearblue.furrygamehub.ui.Bars;
import com.clearblue.furrygamehub.ui.Palette;
import com.clearblue.furrygamehub.ui.Sheet;
import com.clearblue.furrygamehub.ui.Ui;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

/**
 * 我的合集：把一组条目打成一个可以分享出去的小清单。
 *
 * 一条合集就是一条保留消息，主题按合集号走，不含账号 ID；
 * 私有的只留在本机，只有标成公开才允许发到云端。
 */
public class ColActivity extends Activity {

    public static final String EXTRA_CODE = "code";

    private Palette p;
    private LinearLayout body;
    private TextView status;

    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(com.clearblue.furrygamehub.LocaleHelper.wrap(base));
    }

    /** 本页自用的三语入口：匿名监听里的 this 不是 Context，统一走这里。 */
    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        /* 弹窗里改完数据关掉以后，这一页跟着重画；版本号没变就不动 */
        if (hasFocus) {
            com.clearblue.furrygamehub.data.Rev.touch(this, new Runnable() {
                @Override public void run() {
                    status.setText("");
                    render();
                }
            });
        }
    }

    private String tr(String zh, String tw, String en) {
        return L10n.tr(this, zh, tw, en);
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        p = Palette.of(this);
        Bars.edgeToEdge(getWindow());
        try { Bars.sync(this); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "ColActivity"); }
        setContentView(build());
        com.clearblue.furrygamehub.ui.GlassLayer.attach(this);
        String code = getIntent() == null ? "" : getIntent().getStringExtra(EXTRA_CODE);
        if (code != null && code.trim().length() > 0) {
            final String c0 = code.trim();
            status.setText(tr("正在读取…", "正在讀取…", "Reading…"));
            Col.fetch(this, c0, new Col.OnCol() {
                @Override public void done(Col.One one) {
                    if (one == null) {
                        status.setText(tr("没找到这条合集，或者签名不对。",
                                "沒找到這條合集，或者簽名不對。", "Not found, or the signature does not match."));
                        return;
                    }
                    status.setText("");
                    showFetched(one);
                }
            });
        }
    }

    private View build() {
        LinearLayout root = Ui.col(this);
        if (!com.clearblue.furrygamehub.ui.SpringStyle.paintPaper(this, root)) root.setBackgroundColor(p.bg);
        root.setFitsSystemWindows(false);
        LinearLayout head = Ui.row(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        int pad = Ui.dp(this, 16);
        head.setPadding(pad, Ui.dp(this, 14), pad, Ui.dp(this, 8));
        TextView back = Ui.tv(this, tr("‹ 返回", "‹ 返回", "‹ Back"), 14, p.textSub, true);
        back.setPadding(Ui.dp(this, 4), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        head.addView(back);
        TextView title = Ui.tv(this, tr("我的合集", "我的合集", "My collections"), 17, p.text, true);
        head.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView add = Ui.tv(this, tr("＋ 新建", "＋ 新建", "＋ New"), 13, p.primary, true);
        add.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 8));
        add.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { askNew(); }
        });
        head.addView(add);
        /* 订阅：把自己关注的合集放这儿，一条条点进去；有新改动会标「有更新」 */
        TextView subs = Ui.tv(this, tr("订阅", "訂閱", "Subs"), 13, p.primary, true);
        subs.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 2), Ui.dp(this, 8));
        subs.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showSubs(); }
        });
        head.addView(subs);
        root.addView(head);

        status = Ui.tv(this, "", 12, p.textSub);
        status.setPadding(pad, 0, pad, Ui.dp(this, 6));
        root.addView(status);

        ScrollView sv = new ScrollView(this);
        body = Ui.col(this);
        body.setPadding(pad, 0, pad, Ui.dp(this, 28));
        sv.addView(body, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        render();
        return root;
    }

    private void render() {
        body.removeAllViews();
        List<Col.One> list = Col.sorted(this);
        /* 顶部两个去处：公开合集、我订阅的（带未读更新数） */
        LinearLayout shortcuts = Ui.row(this);
        shortcuts.setGravity(Gravity.CENTER_VERTICAL);
        shortcuts.setPadding(0, 0, 0, Ui.dp(this, 10));
        TextView discover = Ui.tv(this, tr("公开合集 ›", "公開合集 ›", "Public lists ›"), 12.5f, p.primary, true);
        discover.setPadding(Ui.dp(this, 4), Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 6));
        discover.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                com.clearblue.furrygamehub.page.ColDiscoverActivity.open(ColActivity.this);
            }
        });
        shortcuts.addView(discover);
        int newer = com.clearblue.furrygamehub.data.ColSub.newerCount(this);
        TextView subs = Ui.tv(this, tr("我的订阅", "我的訂閱", "Subscriptions")
                + "（" + com.clearblue.furrygamehub.data.ColSub.list(this).size() + "）"
                + (newer > 0 ? " · " + newer + tr(" 条有更新", " 條有更新", " updated") : ""),
                12.5f, newer > 0 ? p.primary : p.textSub, true);
        subs.setPadding(Ui.dp(this, 4), Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 6));
        subs.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showSubs(); }
        });
        shortcuts.addView(subs);
        body.addView(shortcuts);
        if (list.isEmpty()) {
            LinearLayout tip = Ui.col(this);
            tip.setPadding(0, Ui.dp(this, 20), 0, 0);
            tip.addView(Ui.tv(this, tr("还没有合集。", "還沒有合集。", "No collections yet."), 13, p.textSub));
            tip.addView(Ui.tv(this, tr(
                            "新建一条，再把条目加进去；标成公开才会发到云端。",
                            "新建一條，再把條目加進去；標成公開才會發到雲端。",
                            "Create one, add entries, then mark it public to publish."),
                    12, p.textSub));
            body.addView(tip);
        }
        for (int i = 0; i < list.size(); i++) {
            final Col.One o = list.get(i);
            LinearLayout card = Ui.col(this);
            card.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
            card.setBackground(com.clearblue.furrygamehub.ui.Pages.cardBg(this, p, 14));
            /* 名字一行：左边可选的小标记色块，右边置顶／隐藏的状态字 */
            LinearLayout nameRow = Ui.row(this);
            nameRow.setGravity(Gravity.CENTER_VERTICAL);
            int look = o.color != 0 ? o.color : p.primary;
            TextView dot = Ui.tv(this, o.cover.length() > 0 ? o.cover : "●", 12, look, true);
            dot.setPadding(0, 0, Ui.dp(this, 7), 0);
            nameRow.addView(dot);
            TextView name = Ui.tv(this, o.name.length() == 0 ? tr("未命名", "未命名", "Untitled") : o.name,
                    15, o.show ? p.text : p.textSub, true);
            nameRow.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            String flag = (o.pin ? tr("置顶", "置頂", "pinned") : "")
                    + (!o.show ? (o.pin ? " · " : "") + tr("已隐藏", "已隱藏", "hidden") : "");
            if (flag.length() > 0) {
                TextView f = Ui.tv(this, flag, 10.5f, p.textSub);
                nameRow.addView(f);
            }
            card.addView(nameRow);
            String sub = (o.hideCount ? tr("条目已隐藏", "條目已隱藏", "count hidden")
                    : o.items.size() + tr(" 条", " 條", " items"))
                    + " · " + (o.pub ? tr("公开", "公開", "public") : tr("仅本机", "僅本機", "local only"))
                    + " · " + com.clearblue.furrygamehub.data.When.stamp(o.at);
            card.addView(Ui.tv(this, sub + (o.note.length() == 0 ? "" : "\n" + o.note), 11.5f, p.textSub));
            Ui.clickable(this, card, p, 14);
            card.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { open(o.uid); }
            });
            body.addView(card, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            body.addView(Ui.spacer(this, 10));
        }
        LinearLayout byId = Ui.row(this);
        byId.setGravity(Gravity.CENTER_VERTICAL);
        byId.setPadding(0, Ui.dp(this, 12), 0, 0);
        final EditText input = new EditText(this);
        input.setHint(tr("输入别人的合集号", "輸入別人的合集號", "Others' collection code"));
        input.setTextSize(13);
        input.setTextColor(p.text);
        input.setHintTextColor(p.textSub);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setSingleLine(true);
        byId.addView(input, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView look = Ui.tv(this, tr("查看", "查看", "Open"), 13, p.primary, true);
        look.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 8));
        look.setOnClickListener(Ui.onceTap(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String code = input.getText() == null ? "" : input.getText().toString().trim();
                if (code.length() == 0) return;
                status.setText(tr("正在读取…", "正在讀取…", "Reading…"));
                Col.fetch(ColActivity.this, code, new Col.OnCol() {
                    @Override public void done(final Col.One one) {
                        if (one == null) {
                            status.setText(tr("没找到这条合集，或者签名不对。",
                                    "沒找到這條合集，或者簽名不對。", "Not found, or the signature does not match."));
                            return;
                        }
                        status.setText("");
                        showFetched(one);
                    }
                });
            }
        }));
        byId.addView(look);
        body.addView(byId);

        /* 备份与换机：整份导出成一段 JSON，粘贴回来就能合并 */
        LinearLayout io = Ui.row(this);
        io.setPadding(0, Ui.dp(this, 10), 0, 0);
        TextView exp = Ui.tv(this, tr("导出全部合集", "匯出全部合集", "Export all"), 12.5f, p.primary, true);
        exp.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
        exp.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { exportAll(); }
        });
        io.addView(exp);
        TextView imp = Ui.tv(this, tr("导入合集", "匯入合集", "Import"), 12.5f, p.primary, true);
        imp.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
        imp.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { importSheet(); }
        });
        io.addView(imp);
        body.addView(io);
    }

    /** 把一个标签下的条目（最多 60 条）自动收进新建的合集；建完按公开与否决定是否发一次。 */
    private void fillByTag(final String uid, final String tag, final boolean pub) {
        status.setText(tr("正在按标签收录…", "正在按標籤收錄…", "Filling by tag…"));
        new Thread(new Runnable() {
            @Override public void run() {
                int got = 0;
                try {
                    com.clearblue.furrygamehub.data.AppDb db = DataStore.get(ColActivity.this).db();
                    com.clearblue.furrygamehub.data.AppDb.Filter f =
                            new com.clearblue.furrygamehub.data.AppDb.Filter();
                    f.tags.add(tag);
                    java.util.List<DataStore.Software> list = db.page(f, 0, 60);
                    Col.One o = Col.byUid(ColActivity.this, uid);
                    if (o != null && list != null) {
                        for (int i = 0; i < list.size(); i++) {
                            String id = String.valueOf(list.get(i).id);
                            if (!o.items.contains(id)) o.items.add(id);
                        }
                        o.at = System.currentTimeMillis();
                        Col.update(ColActivity.this, o);
                        got = o.items.size();
                    }
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "ColActivity"); }
                final int n = got;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        status.setText(n == 0
                                ? tr("这个标签下没有条目，合集是空的", "這個標籤下沒有條目，合集是空的",
                                "No entries under that tag; the list stays empty")
                                : tr("已收录 ", "已收錄 ", "Added ") + n + tr(" 条", " 條", " entries"));
                        render();
                        if (pub) publish(uid);
                    }
                });
            }
        }, "fgh-col-tag").start();
    }

    /** 导出全部合集：写成一段 JSON，通过分享发出去（也可以用「导入」把它粘贴回来）。 */
    private void exportAll() {
        final String text = Col.exportText(this);
        LinearLayout box = Sheet.body(this, p);
        box.addView(Sheet.title(this, p, tr("导出全部合集", "匯出全部合集", "Export all collections")));
        box.addView(Sheet.note(this, p, tr("下面是这台手机上的全部合集（含条目号与设置）。可以复制走，或者分享成文件。",
                "下面是這台手機上的全部合集（含條目號與設定）。可以複製走，或者分享成檔案。",
                "Everything on this phone, including entry ids and settings. Copy it or share it as a file.")));
        final EditText out = new EditText(this);
        out.setText(text);
        out.setTextSize(10.5f);
        out.setTextColor(p.text);
        out.setSingleLine(false);
        out.setMinLines(4);
        box.addView(out);
        LinearLayout copy = Sheet.row(this, p, tr("复制这段文本", "複製這段文字", "Copy this text"), null, p.primary);
        copy.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    android.content.ClipboardManager cm = (android.content.ClipboardManager)
                            getSystemService(CLIPBOARD_SERVICE);
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("collections", text));
                    Toast.makeText(ColActivity.this, tr("已复制", "已複製", "Copied"), Toast.LENGTH_SHORT).show();
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "ColActivity"); }
            }
        });
        box.addView(copy);
        LinearLayout share = Sheet.row(this, p, tr("分享成文件", "分享成檔案", "Share as file"), null, p.text);
        share.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    java.io.File dir = new java.io.File(getCacheDir(), "col-export");
                    if (!dir.exists()) dir.mkdirs();
                    String name = "fgh-collections-" + new java.text.SimpleDateFormat("yyyyMMdd-HHmm",
                            java.util.Locale.US).format(new java.util.Date()) + ".json";
                    java.io.File ff = new java.io.File(dir, name);
                    java.io.FileOutputStream fo = new java.io.FileOutputStream(ff);
                    fo.write(text.getBytes("UTF-8"));
                    fo.flush();
                    fo.close();
                    android.content.Intent i = new android.content.Intent(android.content.Intent.ACTION_SEND);
                    i.setType("application/json");
                    i.putExtra(android.content.Intent.EXTRA_STREAM,
                            com.clearblue.furrygamehub.data.ExportProvider.uriFor(ColActivity.this, ff));
                    i.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    startActivity(android.content.Intent.createChooser(i,
                            tr("分享合集备份", "分享合集備份", "Share collection backup")));
                } catch (Throwable t) {
                    Toast.makeText(ColActivity.this, tr("分享失败：缓存目录不可写", "分享失敗：快取目錄不可寫",
                            "Share failed: cache not writable"), Toast.LENGTH_SHORT).show();
                }
            }
        });
        box.addView(share);
        LinearLayout close = Sheet.row(this, p, tr("关闭", "關閉", "Close"), null, p.textSub);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { Sheet.dismissTop(ColActivity.this); }
        });
        box.addView(close);
        Sheet.show(this, p, box);
    }

    /** 导入：粘贴一段导出的 JSON，按合集号合并。 */
    private void importSheet() {
        LinearLayout box = Sheet.body(this, p);
        box.addView(Sheet.title(this, p, tr("导入合集", "匯入合集", "Import collections")));
        box.addView(Sheet.note(this, p, tr("把你复制的那段 JSON 粘进来。同一条合集两边都有时，用更新的一份；"
                        + "本机的显示、置顶、配色不会被覆盖。",
                "把你複製的那段 JSON 貼進來。同一條合集兩邊都有時，用更新的一份；"
                        + "本機的顯示、置頂、配色不會被覆蓋。",
                "Paste the exported JSON. When both sides have the same list, the newer one wins; "
                        + "local show, pin and colour settings are kept.")));
        final EditText in = new EditText(this);
        in.setHint(tr("粘贴 JSON", "貼上 JSON", "Paste JSON"));
        in.setTextSize(11);
        in.setTextColor(p.text);
        in.setHintTextColor(p.textSub);
        in.setSingleLine(false);
        in.setMinLines(4);
        box.addView(in);
        LinearLayout ok = Sheet.row(this, p, tr("合并进来", "合併進來", "Merge"), null, p.primary);
        ok.setOnClickListener(Ui.onceTap(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String txt = in.getText() == null ? "" : in.getText().toString();
                int n = Col.importText(ColActivity.this, txt);
                Sheet.dismissTop(ColActivity.this);
                Toast.makeText(ColActivity.this, n == 0
                                ? tr("没读到可导入的合集，检查一下文本是否完整", "沒讀到可匯入的合集，檢查一下文字是否完整",
                                "Nothing to import; check the text is complete")
                                : tr("已合并 " + n + " 条", "已合併 " + n + " 條", "Merged " + n),
                        Toast.LENGTH_LONG).show();
                render();
            }
        }));
        box.addView(ok);
        LinearLayout cancel = Sheet.row(this, p, tr("取消", "取消", "Cancel"), null, p.textSub);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { Sheet.dismissTop(ColActivity.this); }
        });
        box.addView(cancel);
        Sheet.show(this, p, box);
    }

    private void askNew() {
        final LinearLayout box = Sheet.body(this, p);
        box.addView(Sheet.title(this, p, tr("新建合集", "新建合集", "New collection")));
        box.addView(Sheet.note(this, p, tr(
                        "名字与说明都可以后改；只有标成公开的才会发到云端。",
                        "名字與說明都可以後改；只有標成公開的才會發到雲端。",
                        "You can rename it later. Only public ones are published.")));
        final EditText name = new EditText(this);
        name.setHint(tr("合集名字", "合集名字", "Collection name"));
        name.setTextSize(14);
        name.setTextColor(p.text);
        name.setHintTextColor(p.textSub);
        box.addView(name);
        final EditText note = new EditText(this);
        note.setHint(tr("一句说明（可留空）", "一句說明（可留空）", "One line of note (optional)"));
        note.setTextSize(13);
        note.setTextColor(p.text);
        note.setHintTextColor(p.textSub);
        box.addView(note);
        final boolean[] pub = new boolean[]{false};
        final int[] pickColor = new int[]{0};
        box.addView(Sheet.note(this, p, tr("标记颜色（点一下换一个）：", "標記顏色（點一下換一個）：",
                "Mark colour (tap to cycle):")));
        final com.clearblue.furrygamehub.ui.FlowLayout swatches =
                new com.clearblue.furrygamehub.ui.FlowLayout(this, Ui.dp(this, 6), Ui.dp(this, 6));
        final int[] colors = new int[]{0, 0xFF16B98C, 0xFF3A7BFD, 0xFFB44BD6, 0xFFE0A020,
                0xFFD94A4A, 0xFF2AAE6F, 0xFF6C6CFF};
        final TextView[] dots = new TextView[colors.length];
        for (int i = 0; i < colors.length; i++) {
            final int idx = i;
            TextView d = Ui.tv(this, i == 0 ? "默认" : "●", 12,
                    colors[i] == 0 ? p.textSub : colors[i], true);
            d.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 6));
            d.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    pickColor[0] = colors[idx];
                    for (int k = 0; k < dots.length; k++) {
                        boolean on = k == idx;
                        dots[k].setBackground(on
                                ? com.clearblue.furrygamehub.ui.Ui.pressable(ColActivity.this, p, colors[k] == 0
                                ? p.surfaceAlt : colors[k], 12f) : null);
                    }
                }
            });
            dots[i] = d;
            swatches.addView(d);
        }
        box.addView(swatches);
        LinearLayout visRow = Sheet.row(this, p, tr("仅本机（点一下改成公开）", "僅本機（點一下改成公開）",
                "Local only (tap to publish)"), null, p.textSub);
        final TextView visText = visRow.getChildCount() > 0 && visRow.getChildAt(0) instanceof TextView
                ? (TextView) visRow.getChildAt(0) : null;
        visRow.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                pub[0] = !pub[0];
                if (visText == null) return;
                visText.setText(pub[0]
                        ? tr("公开：会发到云端", "公開：會發到雲端", "Public: published to the cloud")
                        : tr("仅本机（点一下改成公开）", "僅本機（點一下改成公開）", "Local only (tap to publish)"));
            }
        });
        box.addView(visRow);
        box.addView(Sheet.note(this, p, tr("按标签自动收录（可选）：填一个标签，比如 furry、像素、开源，建好后把该标签下的条目自动放进来（最多 60 条）。",
                "按標籤自動收錄（可選）：填一個標籤，比如 furry、像素、開源，建好後把該標籤下的條目自動放進來（最多 60 條）。",
                "Auto-fill by tag (optional): enter a tag such as furry, pixel or open source; up to 60 entries are added.")));
        final EditText tagIn = new EditText(this);
        tagIn.setHint(tr("标签（可留空）", "標籤（可留空）", "Tag (optional)"));
        tagIn.setTextSize(13);
        tagIn.setTextColor(p.text);
        tagIn.setHintTextColor(p.textSub);
        box.addView(tagIn);
        final LinearLayout ok = Sheet.row(this, p, tr("建好了", "建好了", "Create"), null, p.primary);
        ok.setOnClickListener(Ui.onceTap(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String n = name.getText() == null ? "" : name.getText().toString().trim();
                String d = note.getText() == null ? "" : note.getText().toString().trim();
                if (n.length() == 0) n = tr("未命名", "未命名", "Untitled");
                Col.One o = Col.create(ColActivity.this, n, d, pub[0]);
                if (pickColor[0] != 0) Col.setLook(ColActivity.this, o.uid, pickColor[0], "");
                final String tag = tagIn.getText() == null ? "" : tagIn.getText().toString().trim();
                Sheet.dismissTop(ColActivity.this);
                render();
                if (tag.length() > 0) fillByTag(o.uid, tag, pub[0]);
                else if (o.pub) publish(o.uid);
            }
        }));
        box.addView(ok);
        LinearLayout cancel = Sheet.row(this, p, tr("取消", "取消", "Cancel"), null, p.textSub);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { Sheet.dismissTop(ColActivity.this); }
        });
        box.addView(cancel);
        Sheet.show(this, p, box);
    }

    private void open(final String uid) {
        final Col.One o = Col.byUid(this, uid);
        if (o == null) { render(); return; }
        final LinearLayout box = Sheet.body(this, p);
        box.addView(Sheet.title(this, p, o.name.length() == 0 ? tr("未命名", "未命名", "Untitled") : o.name));
        box.addView(Sheet.note(this, p, tr("合集号 ", "合集號 ", "Code ")
                + o.uid + " · " + o.items.size() + tr(" 条", " 條", " items")
                + "\n" + (o.pub ? tr("公开：别人可以用合集号读到", "公開：別人可以用合集號讀到",
                        "Public: anyone with the code can read it")
                        : tr("仅本机：不会离开这台手机", "僅本機：不會離開這台手機",
                        "Local only: stays on this phone"))));
        addRow(box, tr("复制合集号", "複製合集號", "Copy code"), p.text, new Runnable() {
            @Override public void run() {
                try {
                    android.content.ClipboardManager cm = (android.content.ClipboardManager)
                            getSystemService(CLIPBOARD_SERVICE);
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("collection", o.uid));
                    Toast.makeText(ColActivity.this, L10n.tr(ColActivity.this, "已复制", "已複製", "Copied"),
                            Toast.LENGTH_SHORT).show();
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "ColActivity"); }
            }
        });
        addRow(box, tr("分享二维码 · 深链", "分享 QR Code · 深鏈", "QR code and link"), p.text, new Runnable() {
            @Override
            public void run() {
                /* 先确认云端有没有这一版（缺了才补），再出码；看码的人直接读云端那份 */
                com.clearblue.furrygamehub.ui.ColShare.open(ColActivity.this, p, o);
            }
        });
        addRow(box, tr("复制文字清单", "複製文字清單", "Copy as text"), p.text, new Runnable() {
            @Override public void run() { copyListText(uid, true); }
        });
        addRow(box, tr("改名字和说明", "改名字和說明", "Rename / edit note"), p.text, new Runnable() {
            @Override public void run() { renameSheet(uid); }
        });
        final int curLook = o.color != 0 ? o.color : p.primary;
        addRow(box, tr("标记与配色", "標記與配色", "Mark and colour"), curLook, new Runnable() {
            @Override public void run() { lookSheet(uid); }
        });
        addRow(box, o.pin ? tr("取消置顶", "取消置頂", "Unpin") : tr("置顶到最前面", "置頂到最前面", "Pin to top"),
                p.text, new Runnable() {
            @Override public void run() {
                Col.setPin(ColActivity.this, uid, !o.pin);
                Sheet.dismissTop(ColActivity.this);
                render();
            }
        });
        addRow(box, tr("往上挪一位", "往上挪一位", "Move up"), p.textSub, new Runnable() {
            @Override public void run() {
                Col.move(ColActivity.this, uid, -1);
                Sheet.dismissTop(ColActivity.this);
                render();
            }
        });
        addRow(box, tr("往下挪一位", "往下挪一位", "Move down"), p.textSub, new Runnable() {
            @Override public void run() {
                Col.move(ColActivity.this, uid, 1);
                Sheet.dismissTop(ColActivity.this);
                render();
            }
        });
        addRow(box, o.show ? tr("显示：正在我的合集里（点一下收起来）", "顯示：正在我的合集裡（點一下收起來）",
                        "Shown in my lists (tap to hide)")
                        : tr("已隐藏（点一下重新显示）", "已隱藏（點一下重新顯示）",
                        "Hidden (tap to show again)"), p.textSub, new Runnable() {
            @Override public void run() {
                Col.setShow(ColActivity.this, uid, !o.show);
                Sheet.dismissTop(ColActivity.this);
                render();
            }
        });
        addRow(box, o.hideCount ? tr("条目数量：已隐藏（点一下显示）", "條目數量：已隱藏（點一下顯示）",
                        "Item count hidden (tap to show)")
                        : tr("条目数量：正在显示（点一下隐藏）", "條目數量：正在顯示（點一下隱藏）",
                        "Item count shown (tap to hide)"), p.textSub, new Runnable() {
            @Override public void run() {
                Col.setHideCount(ColActivity.this, uid, !o.hideCount);
                Sheet.dismissTop(ColActivity.this);
                render();
            }
        });
        addRow(box, o.pub ? tr("改成仅本机", "改成僅本機", "Make it local only")
                : tr("改成公开并发布", "改成公開並發布", "Make it public"), p.primary, new Runnable() {
            @Override public void run() {
                o.pub = !o.pub;
                o.at = System.currentTimeMillis();
                Col.update(ColActivity.this, o);
                Sheet.dismissTop(ColActivity.this);
                render();
                if (o.pub) publish(o.uid);
                else unpublish(o.uid);
            }
        });
        if (o.pub) {
            addRow(box, tr("重新发布一次", "重新發布一次", "Publish again"), p.text, new Runnable() {
                @Override public void run() { publish(o.uid); }
            });
            addRow(box, tr("从云端撤下", "從雲端撤下", "Remove from cloud"), p.textSub, new Runnable() {
                @Override public void run() { unpublish(o.uid); }
            });
        }
        addRow(box, tr("查看条目（", "查看條目（", "View entries (") + o.items.size() + "）",
                p.text, new Runnable() {
            @Override public void run() { showItems(o.uid); }
        });
        addRow(box, o.allow ? tr("留言点赞：已允许（点一下关掉）", "留言點讚：已允許（點一下關掉）",
                        "Interaction on (tap to turn off)")
                        : tr("留言点赞：已关闭（点一下打开）", "留言點讚：已關閉（點一下打開）",
                        "Interaction off (tap to turn on)"), p.textSub, new Runnable() {
            @Override public void run() {
                o.allow = !o.allow;
                o.at = System.currentTimeMillis();
                Col.update(ColActivity.this, o);
                Sheet.dismissTop(ColActivity.this);
                render();
                /* 关了互动就把云端留言一起清掉，并把 al 重新发布，否则别人那边还当是开着的 */
                if (!o.allow) {
                    com.clearblue.furrygamehub.data.Msg.clear(ColActivity.this,
                            com.clearblue.furrygamehub.data.Msg.COL, o.uid);
                }
                if (o.pub) publish(o.uid);
            }
        });
        if (o.allow) {
            addRow(box, tr("留言与点赞", "留言與點讚", "Messages & likes"), p.primary, new Runnable() {
                @Override public void run() {
                    Sheet.dismissTop(ColActivity.this);
                    MsgBoardActivity.open(ColActivity.this, com.clearblue.furrygamehub.data.Msg.COL,
                            o.uid, 0, o.allow);
                }
            });
        }
        addRow(box, tr("删除这条合集", "刪除這條合集", "Delete this collection"), 0xFFD93B3B, new Runnable() {
            @Override public void run() {
                if (o.pub) unpublish(o.uid);
                com.clearblue.furrygamehub.data.Msg.clear(ColActivity.this,
                        com.clearblue.furrygamehub.data.Msg.COL, o.uid);
                Col.remove(ColActivity.this, o.uid);
                Sheet.dismissTop(ColActivity.this);
                render();
            }
        });
        Sheet.show(this, p, box);
    }

    /** Sheet.row 返回的是整行容器，改文案要找到里面那枚 TextView。 */
    private void setRowLabel(LinearLayout row, String text) {
        if (row == null) return;
        for (int i = 0; i < row.getChildCount(); i++) {
            View v = row.getChildAt(i);
            if (v instanceof TextView) { ((TextView) v).setText(text); return; }
        }
    }

    private void addRow(LinearLayout box, String label, int color, final Runnable run) {
        LinearLayout r = Sheet.row(this, p, label, null, color);
        r.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try { run.run(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "ColActivity"); }
            }
        });
        box.addView(r);
    }

    /** 改名字和说明：保存后公开的会自动重发一次，别让云端还挂着旧名字。 */
    private void renameSheet(final String uid) {
        final Col.One o = Col.byUid(this, uid);
        if (o == null) return;
        LinearLayout box = Sheet.body(this, p);
        box.addView(Sheet.title(this, p, tr("改名字和说明", "改名字和說明", "Rename and note")));
        final EditText name = new EditText(this);
        name.setText(o.name);
        name.setHint(tr("合集名字", "合集名字", "Collection name"));
        name.setTextSize(14);
        name.setTextColor(p.text);
        name.setHintTextColor(p.textSub);
        box.addView(name);
        final EditText note = new EditText(this);
        note.setText(o.note);
        note.setHint(tr("一句说明（可留空）", "一句說明（可留空）", "One line of note (optional)"));
        note.setTextSize(13);
        note.setTextColor(p.text);
        note.setHintTextColor(p.textSub);
        box.addView(note);
        LinearLayout ok = Sheet.row(this, p, tr("保存", "儲存", "Save"), null, p.primary);
        ok.setOnClickListener(Ui.onceTap(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String n = name.getText() == null ? "" : name.getText().toString().trim();
                String d = note.getText() == null ? "" : note.getText().toString().trim();
                if (n.length() == 0) n = tr("未命名", "未命名", "Untitled");
                Col.rename(ColActivity.this, uid, n, d);
                Sheet.dismissTop(ColActivity.this);
                render();
                Col.One now = Col.byUid(ColActivity.this, uid);
                if (now != null && now.pub) publish(uid);
            }
        }));
        box.addView(ok);
        LinearLayout cancel = Sheet.row(this, p, tr("取消", "取消", "Cancel"), null, p.textSub);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { Sheet.dismissTop(ColActivity.this); }
        });
        box.addView(cancel);
        Sheet.show(this, p, box);
    }

    /** 标记与配色：色板点一个，标记处填 1～2 个字（比如 ★、新、图）。 */
    private void lookSheet(final String uid) {
        final Col.One o = Col.byUid(this, uid);
        if (o == null) return;
        LinearLayout box = Sheet.body(this, p);
        box.addView(Sheet.title(this, p, tr("标记与配色", "標記與配色", "Mark and colour")));
        box.addView(Sheet.note(this, p, tr("只影响这台手机上「我的合集」的样子，不会发到云端。",
                "只影響這台手機上「我的合集」的樣子，不會發到雲端。",
                "Only changes how your lists look on this phone; nothing is published.")));
        final int[] pick = new int[]{o.color};
        final int[] colors = new int[]{0, 0xFF16B98C, 0xFF3A7BFD, 0xFFB44BD6, 0xFFE0A020,
                0xFFD94A4A, 0xFF2AAE6F, 0xFF6C6CFF};
        com.clearblue.furrygamehub.ui.FlowLayout row =
                new com.clearblue.furrygamehub.ui.FlowLayout(this, Ui.dp(this, 6), Ui.dp(this, 6));
        for (int i = 0; i < colors.length; i++) {
            final int c = colors[i];
            TextView d = Ui.tv(this, c == 0 ? tr("默认", "預設", "Default") : "●", 12,
                    c == 0 ? p.textSub : c, true);
            d.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 6));
            d.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { pick[0] = c; }
            });
            row.addView(d);
        }
        box.addView(row);
        final EditText cover = new EditText(this);
        cover.setText(o.cover);
        cover.setHint(tr("小标记：一个字或一个符号，可留空", "小標記：一個字或一個符號，可留空",
                "Mark: one character or symbol, optional"));
        cover.setTextSize(13);
        cover.setTextColor(p.text);
        cover.setHintTextColor(p.textSub);
        box.addView(cover);
        LinearLayout ok = Sheet.row(this, p, tr("保存", "儲存", "Save"), null, p.primary);
        ok.setOnClickListener(Ui.onceTap(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String cv = cover.getText() == null ? "" : cover.getText().toString().trim();
                if (cv.length() > 2) cv = cv.substring(0, 2);
                Col.setLook(ColActivity.this, uid, pick[0], cv);
                Sheet.dismissTop(ColActivity.this);
                render();
            }
        }));
        box.addView(ok);
        LinearLayout cancel = Sheet.row(this, p, tr("取消", "取消", "Cancel"), null, p.textSub);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { Sheet.dismissTop(ColActivity.this); }
        });
        box.addView(cancel);
        Sheet.show(this, p, box);
    }

    private void showItems(final String uid) {
        final Col.One o = Col.byUid(this, uid);
        if (o == null) return;
        final LinearLayout box = Sheet.body(this, p);
        box.addView(Sheet.title(this, p, tr("合集里的条目", "合集裡的條目", "Entries")));
        box.addView(Sheet.note(this, p, tr("点 ↑ 把它往前挪一位；点条目本身可以在详情页看。批量选择后能一次性移出。",
                "點 ↑ 把它往前挪一位；點條目本身可以在詳情頁看。批量選擇後能一次性移出。",
                "Tap ↑ to move an entry up; tap the entry to open it. Batch mode removes several at once.")));
        if (o.items.isEmpty()) {
            box.addView(Sheet.row(this, p, tr("还没有条目：在应用详情页点「加入合集」",
                    "還沒有條目：在應用詳情頁點「加入合集」",
                    "Empty: open an app and tap Add to collection"), null, p.textSub));
        }
        final AppDb db = DataStore.get(this).db();
        final String[] q = new String[]{""};
        /* 条目一多就找不着，给个只筛这一条合集的搜索框 */
        final EditText[] findRef = new EditText[]{null};
        if (o.items.size() > 6) {
            final EditText find = new EditText(this);
            findRef[0] = find;
            find.setHint(tr("在这条合集里搜条目", "在這條合集裡搜條目", "Search inside this list"));
            find.setTextSize(12.5f);
            find.setTextColor(p.text);
            find.setHintTextColor(p.textSub);
            find.setSingleLine(true);
            box.addView(find);
        }
        final java.util.LinkedHashSet<String> picked = new java.util.LinkedHashSet<String>();
        final boolean[] batch = new boolean[]{false};
        final LinearLayout[] delRef = new LinearLayout[1];
        final LinearLayout rows = Ui.col(this);
        if (!o.items.isEmpty()) box.addView(rows);
        final Runnable[] paint = new Runnable[1];
        paint[0] = new Runnable() {
            @Override public void run() {
                rows.removeAllViews();
                Col.One now = Col.byUid(ColActivity.this, uid);
                if (now == null) return;
                for (int i = 0; i < now.items.size(); i++) {
                    final String id = now.items.get(i);
                    DataStore.Software sw = null;
                    try { sw = db.byId(Long.parseLong(id)); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "ColActivity"); }
                    final String title = sw == null ? ("#" + id) : sw.name;
                    if (q[0].length() > 0 && !title.toLowerCase(java.util.Locale.ROOT).contains(q[0].toLowerCase(java.util.Locale.ROOT))) continue;
                    LinearLayout r = Ui.row(ColActivity.this);
                    r.setGravity(Gravity.CENTER_VERTICAL);
                    if (batch[0]) {
                        TextView mark = Ui.tv(ColActivity.this, picked.contains(id) ? "☑" : "☐", 14,
                                picked.contains(id) ? p.primary : p.textSub, true);
                        mark.setPadding(0, 0, Ui.dp(ColActivity.this, 8), 0);
                        r.addView(mark);
                    }
                    TextView n = Ui.tv(ColActivity.this, (i + 1) + ". " + title, 13,
                            picked.contains(id) ? p.primary : p.text);
                    r.addView(n, new LinearLayout.LayoutParams(0,
                            ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                    final int idx = i;
                    TextView up = Ui.tv(ColActivity.this, "↑", 13, p.textSub, true);
                    up.setPadding(Ui.dp(ColActivity.this, 8), Ui.dp(ColActivity.this, 6),
                            Ui.dp(ColActivity.this, 8), Ui.dp(ColActivity.this, 6));
                    up.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            Col.moveItem(ColActivity.this, uid, id, -1);
                            paint[0].run();
                        }
                    });
                    r.addView(up);
                    TextView out = Ui.tv(ColActivity.this, "✕", 12, 0xFFD93B3B, true);
                    out.setPadding(Ui.dp(ColActivity.this, 6), Ui.dp(ColActivity.this, 6),
                            Ui.dp(ColActivity.this, 4), Ui.dp(ColActivity.this, 6));
                    out.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            Col.toggleItem(ColActivity.this, uid, id);
                            Col.One a = Col.byUid(ColActivity.this, uid);
                            if (a != null && a.pub) publishQuiet(uid);
                            paint[0].run();
                        }
                    });
                    r.addView(out);
                    r.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            if (batch[0]) {
                                if (!picked.remove(id)) picked.add(id);
                                paint[0].run();
                                return;
                            }
                            openEntry(id, title);
                        }
                    });
                    r.setOnLongClickListener(new View.OnLongClickListener() {
                        @Override public boolean onLongClick(View v) {
                            if (batch[0]) return false;
                            moveSheet(uid, id);
                            return true;
                        }
                    });
                    rows.addView(r);
                    if (i != now.items.size() - 1) rows.addView(Ui.divider(ColActivity.this, p));
                }
                if (delRef[0] != null && batch[0]) {
                    setRowLabel(delRef[0], tr("移出所选（", "移出所選（", "Remove selected (")
                            + picked.size() + "）");
                }
            }
        };
        if (findRef[0] != null) {
            findRef[0].addTextChangedListener(new android.text.TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s2, int a, int b, int c) {}
                @Override public void onTextChanged(CharSequence s2, int a, int b, int c) {}
                @Override public void afterTextChanged(android.text.Editable e) {
                    q[0] = e == null ? "" : e.toString().trim();
                    paint[0].run();
                }
            });
        }
        paint[0].run();
        if (!o.items.isEmpty()) {
            final LinearLayout batchBtn = Sheet.row(this, p, tr("批量选择", "批量選擇", "Select several"),
                    null, p.textSub);
            final LinearLayout delBtn = Sheet.row(this, p, tr("移出所选（0）", "移出所選（0）", "Remove selected (0)"),
                    null, 0xFFD93B3B);
            delBtn.setVisibility(View.GONE);
            delRef[0] = delBtn;
            final boolean[] created = new boolean[]{false};
            batchBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    batch[0] = !batch[0];
                    picked.clear();
                    if (!created[0]) { box.addView(delBtn); created[0] = true; }
                    delBtn.setVisibility(batch[0] ? View.VISIBLE : View.GONE);
                    setRowLabel(batchBtn, batch[0] ? tr("退出批量选择", "退出批量選擇", "Leave batch mode")
                            : tr("批量选择", "批量選擇", "Select several"));
                    setRowLabel(delBtn, tr("移出所选（0）", "移出所選（0）", "Remove selected (0)"));
                    paint[0].run();
                }
            });
            /* 选择数量跟着变 */
            delBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (picked.isEmpty()) {
                        Toast.makeText(ColActivity.this, tr("先点几条选上", "先點幾條選上", "Pick some first"),
                                Toast.LENGTH_SHORT).show();
                        return;
                    }
                    int n = Col.removeItems(ColActivity.this, uid, picked);
                    picked.clear();
                    Col.One a = Col.byUid(ColActivity.this, uid);
                    if (a != null && a.pub) publishQuiet(uid);
                    Toast.makeText(ColActivity.this, tr("已移出 " + n + " 条", "已移出 " + n + " 條",
                            "Removed " + n), Toast.LENGTH_SHORT).show();
                    setRowLabel(delBtn, tr("移出所选（0）", "移出所選（0）", "Remove selected (0)"));
                    paint[0].run();
                }
            });
            box.addView(batchBtn);
        }
        LinearLayout close = Sheet.row(this, p, tr("关闭", "關閉", "Close"), null, p.textSub);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { Sheet.dismissTop(ColActivity.this); }
        });
        box.addView(close);
        Sheet.show(this, p, box);
    }

    /**
     * 点合集里的一条：先按库编号找，找不到再按名字找（别人库包编号可能对不上）。
     * 两个都找不到就说清楚是「没导入库」还是「库里没有这条」，并给导入入口，不留白跳转。
     */
    private void openEntry(final String id, final String fallbackName) {
        DataStore.Software s = null;
        try {
            AppDb db = DataStore.get(this).db();
            try { s = db.byId(Long.parseLong(id)); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "ColActivity"); }
            if (s == null && fallbackName != null && fallbackName.trim().length() > 0) {
                s = db.byName(fallbackName.trim());
            }
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "ColActivity"); }
        if (s != null) {
            Sheet.dismissTop(this);
            DetailActivity.open(this, DetailActivity.TYPE_APP, -1, s.id, s.name);
            return;
        }
        final boolean hasLib = com.clearblue.furrygamehub.data.LibraryPack.present(this);
        LinearLayout box = Sheet.body(this, p);
        box.addView(Sheet.title(this, p, fallbackName != null && fallbackName.trim().length() > 0
                ? fallbackName.trim() : tr("这条打不开", "這條打不開", "Cannot open this entry")));
        box.addView(Sheet.note(this, p, hasLib
                ? tr("这台手机的应用库里没有对到这一条（编号 " + id + "，名字也对不上）。可能是库包版本不同，或者库里本来就没有这个应用。",
                "這台手機的應用庫裡沒有對到這一條（編號 " + id + "，名字也對不上）。可能是庫包版本不同，或者庫裡本來就沒有這個應用。",
                "Nothing in this phone's library matches this entry (id " + id + ", name unknown). "
                        + "The library pack may differ, or the app simply is not in it.")
                : tr("这台手机还没导入应用库，所以合集里的条目点不开。到「应用」页导入库包之后，合集里的条目就能直接展开详情页。",
                "這台手機還沒匯入應用庫，所以合集裡的條目點不開。到「應用」頁匯入庫包之後，合集裡的條目就能直接展開詳情頁。",
                "This phone has not imported the app library yet, so entries cannot open. Import the pack on the Apps page and they will.")));
        if (!hasLib) {
            LinearLayout go = Sheet.row(this, p, tr("去导入应用库", "去匯入應用庫", "Import the library"), null, p.primary);
            go.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Sheet.dismissTop(ColActivity.this);
                    try {
                        startActivity(new android.content.Intent(ColActivity.this,
                                com.clearblue.furrygamehub.page.LibraryImportActivity.class));
                    } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "ColActivity"); }
                }
            });
            box.addView(go);
        }
        LinearLayout close = Sheet.row(this, p, tr("关闭", "關閉", "Close"), null, p.textSub);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { Sheet.dismissTop(ColActivity.this); }
        });
        box.addView(close);
        Sheet.show(this, p, box);
    }

    /** 把合集抄成一段文字（序号 + 名字 + 链接），可复制，也可以直接分享出去。 */
    private void copyListText(final String uid, final boolean share) {
        final Col.One o = Col.byUid(this, uid);
        if (o == null) return;
        Toast.makeText(this, tr("正在整理清单…", "正在整理清單…", "Building the text…"),
                Toast.LENGTH_SHORT).show();
        new Thread(new Runnable() {
            @Override public void run() {
                final StringBuilder sb = new StringBuilder();
                String head = o.name.length() == 0 ? tr("未命名合集", "未命名合集", "Untitled list") : o.name;
                sb.append(head).append("\n");
                if (o.note.length() > 0) sb.append(o.note).append("\n");
                sb.append(tr("合集号 ", "合集號 ", "Code ")).append(o.uid)
                        .append(" · ").append(o.items.size()).append(tr(" 条", " 條", " items")).append("\n\n");
                try {
                    com.clearblue.furrygamehub.data.AppDb db =
                            com.clearblue.furrygamehub.data.DataStore.get(getApplicationContext()).db();
                    for (int i = 0; i < o.items.size(); i++) {
                        String id = o.items.get(i);
                        String nm = "#" + id;
                        String url = "";
                        try {
                            com.clearblue.furrygamehub.data.DataStore.Software sw = db.byId(Long.parseLong(id));
                            if (sw != null) {
                                nm = sw.name;
                                url = sw.link == null ? "" : sw.link;
                            }
                        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "ColActivity"); }
                        sb.append(i + 1).append(". ").append(nm);
                        if (url.length() > 0) sb.append(" — ").append(url);
                        sb.append("\n");
                    }
                } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "ColActivity"); }
                sb.append("\n").append("furrygamehub://col/").append(o.uid);
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (isFinishing()) return;
                        try {
                            android.content.ClipboardManager cm = (android.content.ClipboardManager)
                                    getSystemService(CLIPBOARD_SERVICE);
                            cm.setPrimaryClip(android.content.ClipData.newPlainText("collection", sb.toString()));
                        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "ColActivity"); }
                        Toast.makeText(ColActivity.this, tr("清单已复制", "清單已複製", "Copied"),
                                Toast.LENGTH_SHORT).show();
                        if (!share) return;
                        try {
                            android.content.Intent it = new android.content.Intent(android.content.Intent.ACTION_SEND);
                            it.setType("text/plain");
                            it.putExtra(android.content.Intent.EXTRA_TEXT, sb.toString());
                            startActivity(android.content.Intent.createChooser(it,
                                    tr("分享清单", "分享清單", "Share the list")));
                        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "ColActivity"); }
                    }
                });
            }
        }).start();
    }

    /** 把一条条目从这条合集挪到另一条（或者新建一条装进去）。 */
    private void moveSheet(final String fromUid, final String appId) {
        final LinearLayout box = Sheet.body(this, p);
        box.addView(Sheet.title(this, p, tr("移到另一条合集", "移到另一條合集", "Move to another list")));
        java.util.List<Col.One> all = Col.visible(this);
        int n = 0;
        for (int i = 0; i < all.size(); i++) {
            final Col.One t = all.get(i);
            if (t.uid.equals(fromUid)) continue;
            if (t.items.contains(appId)) continue;
            n++;
            LinearLayout r = Sheet.row(this, p, t.name.length() == 0 ? tr("未命名", "未命名", "Untitled") : t.name,
                    t.items.size() + tr(" 条", " 條", " items"), p.text);
            r.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Col.toggleItem(ColActivity.this, t.uid, appId);
                    Col.toggleItem(ColActivity.this, fromUid, appId);
                    Sheet.dismissTop(ColActivity.this);
                    Toast.makeText(ColActivity.this, tr("已挪到「", "已挪到「", "Moved to ")
                            + t.name + "」", Toast.LENGTH_SHORT).show();
                }
            });
            box.addView(r);
        }
        if (n == 0) {
            box.addView(Sheet.note(this, p, tr("没有别的合集能装，下面新建一条。",
                    "沒有別的合集能裝，下面新建一條。", "No other list fits; create one below.")));
        }
        final EditText nm = new EditText(this);
        nm.setHint(tr("新建一条并挪进去", "新建一條並挪進去", "New list name"));
        nm.setTextSize(13);
        nm.setTextColor(p.text);
        nm.setHintTextColor(p.textSub);
        box.addView(nm);
        LinearLayout mk = Sheet.row(this, p, tr("新建并挪过去", "新建並挪過去", "Create and move"), null, p.primary);
        mk.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String name = nm.getText() == null ? "" : nm.getText().toString().trim();
                if (name.length() == 0) name = tr("未命名", "未命名", "Untitled");
                Col.One nw = Col.create(ColActivity.this, name, "", false);
                Col.toggleItem(ColActivity.this, nw.uid, appId);
                Col.toggleItem(ColActivity.this, fromUid, appId);
                Sheet.dismissTop(ColActivity.this);
                Toast.makeText(ColActivity.this, tr("已挪到新合集", "已挪到新合集", "Moved to the new list"),
                        Toast.LENGTH_SHORT).show();
            }
        });
        box.addView(mk);
        LinearLayout close = Sheet.row(this, p, tr("关闭", "關閉", "Close"), null, p.textSub);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { Sheet.dismissTop(ColActivity.this); }
        });
        box.addView(close);
        Sheet.show(this, p, box);
    }

    /** 改完条目顺手重发一次公开合集，但不打断界面（不弹提示、不重建弹窗）。 */
    private void publishQuiet(final String uid) {
        final Col.One o = Col.byUid(this, uid);
        if (o == null || !o.pub) return;
        Col.publish(this, o, null);
    }

    private void showFetched(Col.One one) {
        /* 这条其实是我自己的：直接进管理弹窗，能改名、改配色、加条目 */
        if (one.uid != null && Col.byUid(this, one.uid) != null) {
            render();
            open(one.uid);
            return;
        }
        LinearLayout box = Sheet.body(this, p);
        box.addView(Sheet.title(this, p, one.name));
        box.addView(Sheet.note(this, p, (one.note.length() == 0 ? "" : one.note + "\n") 
                + one.items.size() + tr(" 条 · ", " 條 · ", " items · ") + com.clearblue.furrygamehub.data.When.stamp(one.at)));
        AppDb db = DataStore.get(this).db();
        for (int i = 0; i < one.items.size(); i++) {
            DataStore.Software s = null;
            try { s = db.byId(Long.parseLong(one.items.get(i))); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "ColActivity"); }
            final String known = i < one.names.size() ? one.names.get(i) : "";
            final String title = s != null ? s.name
                    : (known != null && known.length() > 0 ? known : ("#" + one.items.get(i)));
            final String eid = one.items.get(i);
            LinearLayout r = Sheet.row(this, p, title, null, p.text);
            r.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { openEntry(eid, known); }
            });
            box.addView(r);
        }
        /* 别人的合集也能抄一份到自己这儿继续改：只抄条目 id，不动原合集 */
        LinearLayout clone = Sheet.row(this, p, tr("存一份到我的合集", "存一份到我的合集", "Save a copy to my lists"),
                null, p.text);
        clone.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Col.One nw = Col.cloneFrom(ColActivity.this, one,
                        tr("副本 · ", "副本 · ", "Copy of ") + (one.name.length() == 0
                                ? tr("未命名", "未命名", "Untitled") : one.name));
                Sheet.dismissTop(ColActivity.this);
                Toast.makeText(ColActivity.this, tr("已存成我的一条合集（仅本机），可再编辑",
                        "已存成我的一條合集（僅本機），可再編輯",
                        "Saved as your own local list; you can edit it"), Toast.LENGTH_SHORT).show();
                if (nw != null) status.setText("");
            }
        });
        box.addView(clone);
        /* 订阅：别人这条合集以后改了，会发现「有更新」 */
        if (!com.clearblue.furrygamehub.data.ColSub.has(this, one.uid)) {
            LinearLayout sub = Sheet.row(this, p, tr("订阅这条合集", "訂閱這條合集", "Subscribe to this list"),
                    null, p.primary);
            sub.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    com.clearblue.furrygamehub.data.ColSub.toggle(ColActivity.this, one.uid, one.name, one.at);
                    Sheet.dismissTop(ColActivity.this);
                    Toast.makeText(ColActivity.this, tr("已订阅，有更新会在「订阅」里标出来",
                            "已訂閱，有更新會在「訂閱」裡標出來", "Subscribed; updates are marked in Subs"),
                            Toast.LENGTH_SHORT).show();
                }
            });
            box.addView(sub);
        }
        LinearLayout close = Sheet.row(this, p, tr("关闭", "關閉", "Close"), null, p.textSub);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { Sheet.dismissTop(ColActivity.this); }
        });
        box.addView(close);
        Sheet.show(this, p, box);
    }

    private void publish(final String uid) {
        final Col.One o = Col.byUid(this, uid);
        if (o == null) return;
        status.setText(tr("正在发布…", "正在發布…", "Publishing…"));
        /* 回调是从后台线程回来的：这里要动界面，必须先回主线程 */
        Col.publish(this, o, new CloudCard.Done() {
            @Override public void ok(String msg) {
                final String line = tr("已发布：别人用合集号就能读到",
                        "已發布：別人用合集號就能讀到", "Published: readable by its code");
                Bg.ui(new Runnable() { @Override public void run() {
                    status.setText(line);
                    com.clearblue.furrygamehub.data.Audit.noteLocal(ColActivity.this,
                            com.clearblue.furrygamehub.data.Audit.COL_PUB,
                            tr("合集 ", "合集 ", "Collection ") + uid + " · " + o.items.size() + tr(" 条", " 條", " items"));
                } });
            }
            @Override public void fail(String msg) {
                final String line = tr("没发出去，检查网络或云端服务器设置",
                        "沒發出去，檢查網路或雲端伺服器設定", "Not published; check the network or MQ servers");
                Bg.ui(new Runnable() { @Override public void run() { status.setText(line); } });
            }
        });
    }

    private void unpublish(final String uid) {
        status.setText(tr("正在撤下…", "正在撤下…", "Removing…"));
        Col.unpublish(this, uid, new CloudCard.Done() {
            @Override public void ok(String msg) {
                final String line = tr("已从云端撤下", "已從雲端撤下", "Removed from the cloud");
                Bg.ui(new Runnable() { @Override public void run() {
                    status.setText(line);
                    com.clearblue.furrygamehub.data.Audit.noteLocal(ColActivity.this,
                            com.clearblue.furrygamehub.data.Audit.COL_UNPUB,
                            tr("合集 ", "合集 ", "Collection ") + uid);
                } });
            }
            @Override public void fail(String msg) {
                final String line = tr("撤回失败，稍后再试", "撤回失敗，稍後再試", "Could not remove; try again later");
                Bg.ui(new Runnable() { @Override public void run() { status.setText(line); } });
            }
        });
    }

    /** 从合集号直接读一条公开合集（发现页用）。 */
    public static void openCode(Activity a, String code) {
        try {
            Intent i = new Intent(a, ColActivity.class);
            i.putExtra(EXTRA_CODE, code == null ? "" : code);
            a.startActivity(i);
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "ColActivity"); }
    }

    /** 外部入口：直接打开本页（个人页、详情页都会用）。 */
    public static void open(Activity a) {
        try {
            a.startActivity(new Intent(a, ColActivity.class));
        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "ColActivity"); }
    }

    /** 订阅列表：点一条进合集，长按取消订阅，右上角可以拉一轮看有没有更新。 */
    private void showSubs() {
        final java.util.List<com.clearblue.furrygamehub.data.ColSub.Sub> all =
                com.clearblue.furrygamehub.data.ColSub.list(this);
        final android.app.Dialog[] hold = new android.app.Dialog[1];
        LinearLayout body = Sheet.body(this, p);
        body.addView(Sheet.title(this, p, tr("我订阅的合集", "我訂閱的合集", "Subscribed lists")));
        body.addView(Sheet.note(this, p, tr("点一条进去看，长按取消订阅；只在发现页点「订阅」过的才会在这里。",
                "點一條進去看，長按取消訂閱；只在發現頁點「訂閱」過的才會在這裡。",
                "Tap to open, long-press to unsubscribe. Only lists you subscribed on the Discover page show here.")));
        if (all.isEmpty()) {
            body.addView(Sheet.note(this, p, tr("还没订阅任何合集。去「公开合集」页点一条右边的「＋ 订阅」。",
                    "還沒訂閱任何合集。去「公開合集」頁點一條右邊的「＋ 訂閱」。",
                    "No subscriptions yet. Open Public lists and tap ＋ Subscribe.")));
        } else {
            for (int i = 0; i < all.size(); i++) {
                final com.clearblue.furrygamehub.data.ColSub.Sub su = all.get(i);
                String nm = (su.name == null || su.name.length() == 0 ? su.uid : su.name)
                        + (su.newer ? tr("（有更新）", "（有更新）", " (updated)") : "");
                LinearLayout row = Sheet.row(this, p, nm, null, su.newer ? p.primary : p.text);
                row.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        com.clearblue.furrygamehub.data.ColSub.markSeen(ColActivity.this, su.uid);
                        if (hold[0] != null) hold[0].dismiss();
                        if (Col.byUid(ColActivity.this, su.uid) != null) open(su.uid);
                        else ColActivity.openCode(ColActivity.this, su.uid);
                    }
                });
                row.setOnLongClickListener(new View.OnLongClickListener() {
                    @Override public boolean onLongClick(View v) {
                        com.clearblue.furrygamehub.data.ColSub.remove(ColActivity.this, su.uid);
                        if (hold[0] != null) hold[0].dismiss();
                        Toast.makeText(ColActivity.this, tr("已取消订阅", "已取消訂閱", "Unsubscribed"),
                                Toast.LENGTH_SHORT).show();
                        return true;
                    }
                });
                body.addView(row);
            }
            LinearLayout pull = Sheet.row(this, p, tr("拉一轮看有没有更新", "拉一輪看有沒有更新", "Check for updates"),
                    null, p.primary);
            pull.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Toast.makeText(ColActivity.this, tr("正在拉…", "正在拉…", "Checking…"),
                            Toast.LENGTH_SHORT).show();
                    com.clearblue.furrygamehub.data.ColSub.refresh(ColActivity.this, new Runnable() {
                        @Override public void run() {
                            if (isFinishing()) return;
                            if (hold[0] != null) hold[0].dismiss();
                            showSubs();
                        }
                    });
                }
            });
            body.addView(pull);
        }
        LinearLayout close = Sheet.row(this, p, tr("关闭", "關閉", "Close"), null, p.textSub);
        body.addView(close);
        hold[0] = Sheet.show(this, p, body);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (hold[0] != null) hold[0].dismiss(); }
        });
    }

    @Override public void onConfigurationChanged(android.content.res.Configuration nc) {
        super.onConfigurationChanged(nc);
        /* 清单里声明了 configChanges，系统不会重建；不重建的话横屏后还是竖屏那套宽度，
           内容被拉扁、搜索框被挤。这里主动按新窗口重算一次。 */
        Ui.rebuildOnConfigChange(this);
    }
}
