package com.clearblue.furrygamehub.page;

import com.clearblue.furrygamehub.*;
import com.clearblue.furrygamehub.core.*;
import com.clearblue.furrygamehub.data.*;
import com.clearblue.furrygamehub.ui.*;
import com.clearblue.furrygamehub.plugin.*;
import com.clearblue.furrygamehub.link.*;
import com.clearblue.furrygamehub.legal.*;
import com.clearblue.furrygamehub.edition.*;
import com.clearblue.furrygamehub.wallpaper.*;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * 「输入码 / 链接」：手打、粘贴、从扫一扫转过来，都在这一个地方看结果再决定跳不跳。
 *
 * 以前只能扫码，码看不清（纸质印糊、屏幕反光）就卡住；有人把链接发到聊天里，
 * 也只能靠剪贴板提示。这里给一个明确的落脚点：粘进去立刻告诉你是名片、合集还是网页，
 * 再点「打开」。
 */
public class CodeInputActivity extends Activity {

    public static final String EXTRA_TEXT = "text";

    public static void open(Activity from) {
        try { from.startActivity(new Intent(from, CodeInputActivity.class)); }
        catch (Throwable t) { Err.silent(t, "CodeInputActivity.open"); }
    }

    private Palette p;
    private EditText input;
    private TextView result, resultSub;
    private TextView openBtn;
    private DeepParse parsed = DeepParse.of("");

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        p = Palette.of(this);

        FrameLayout page = new FrameLayout(this);
        if (!SpringStyle.paintPaper(this, page)) page.setBackgroundColor(p.bg);
        if (GlassStyle.on(this)) {
            page.addView(new GlassWallpaperView(this, WallpaperStore.resolve(this)),
                    new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT));
            page.addView(new GlassSheenView(this),
                    new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT));
        }
        ScrollView sc = Ui.scroll(this);
        LinearLayout col = Ui.col(this);
        sc.addView(col, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        page.addView(sc, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        col.setPadding(Ui.dp(this, 18) + SystemBars.left(),
                Ui.dp(this, 16) + SystemBars.top(),
                Ui.dp(this, 18) + SystemBars.right(),
                Ui.dp(this, 28) + SystemBars.bottom());

        LinearLayout bar = Ui.row(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = Ui.tv(this, "‹ " + L10n.tr(this, "返回", "返回", "Back"), 13.5f, p.primary, true);
        back.setPadding(Ui.dp(this, 2), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 6));
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        bar.addView(back);
        bar.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        TextView scan = Ui.tv(this, L10n.tr(this, "扫一扫", "掃一掃", "Scan"), 13, p.primary, true);
        scan.setPadding(Ui.dp(this, 12), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 6));
        scan.setBackground(Ui.bg(this, p.surfaceAlt, 12));
        scan.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { QrScanActivity.open(CodeInputActivity.this); }
        });
        bar.addView(scan);
        col.addView(bar);

        TextView title = Ui.tv(this, L10n.tr(this, "输入码或链接", "輸入碼或連結", "Enter a code or link"), 24, p.text, true);
        title.setPadding(0, Ui.dp(this, 10), 0, 0);
        col.addView(title);
        TextView note = Ui.tv(this, L10n.tr(this,
                        "合集链接、名片链接、网址都认；光秃秃的合集号也认。粘贴进来就自动判断。",
                        "合集連結、名片連結、網址都認；光禿禿的合集號也認。貼進來就自動判斷。",
                        "Collection links, card links, web addresses and bare collection codes all work; "
                                + "it detects the type as you paste."),
                12, p.textSub);
        note.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 12));
        col.addView(note);

        input = new EditText(this);
        input.setHint(L10n.tr(this, "furrygamehub://col/… 或一段合集号",
                "furrygamehub://col/… 或一段合集號", "furrygamehub://col/… or a collection code"));
        input.setTextSize(14);
        input.setTextColor(p.text);
        input.setHintTextColor(p.textSub);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setSingleLine(false);
        input.setMaxLines(3);
        input.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        input.setBackground(Ui.bg(this, p.surfaceAlt, 14));
        String pre = getIntent() == null ? null : getIntent().getStringExtra(EXTRA_TEXT);
        if (pre != null && pre.length() > 0) input.setText(pre);
        col.addView(input);

        result = Ui.tv(this, "", 13.5f, p.text, true);
        result.setPadding(0, Ui.dp(this, 14), 0, 0);
        col.addView(result);
        resultSub = Ui.tv(this, "", 11.5f, p.textSub);
        resultSub.setPadding(0, Ui.dp(this, 4), 0, 0);
        col.addView(resultSub);

        LinearLayout actions = Ui.row(this);
        actions.setPadding(0, Ui.dp(this, 12), 0, 0);
        openBtn = pill(L10n.tr(this, "打开", "打開", "Open"), true, new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (parsed.openable()) {
                    parsed.open(CodeInputActivity.this);
                } else if (parsed.raw.length() > 0) {
                    Plugins.copyToClipboard(CodeInputActivity.this, parsed.raw, R.string.link_copied);
                }
            }
        });
        actions.addView(openBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView paste = pill(L10n.tr(this, "粘贴", "貼上", "Paste"), false, new View.OnClickListener() {
            @Override public void onClick(View v) { pasteFromClipboard(); }
        });
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        plp.leftMargin = Ui.dp(this, 8);
        actions.addView(paste, plp);
        col.addView(actions);

        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable e) { analyze(e == null ? "" : e.toString()); }
        });
        analyze(input.getText() == null ? "" : input.getText().toString());

        setContentView(page);
        com.clearblue.furrygamehub.ui.GlassLayer.attach(this);
        GlassPages.legibleTree(this, p, page);
        input.requestFocus();
    }

    private TextView pill(String s, boolean primary, View.OnClickListener l) {
        TextView t = Ui.tv(this, s, 14.5f, primary ? (GlassStyle.on(this) ? p.primary : 0xFFFFFFFF) : p.text, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 12));
        t.setBackground(primary
                ? (GlassStyle.on(this) ? GlassStyle.row(this, p.primary) : Ui.bg(this, p.primary, 14))
                : Ui.bg(this, p.surfaceAlt, 14));
        if (primary && GlassStyle.on(this)) t.setTextColor(p.primary);
        t.setOnClickListener(l);
        return t;
    }

    private void pasteFromClipboard() {
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm == null || !cm.hasPrimaryClip()) return;
            ClipData cd = cm.getPrimaryClip();
            if (cd == null || cd.getItemCount() == 0) return;
            CharSequence t = cd.getItemAt(0).coerceToText(this);
            if (t != null) input.setText(t.toString().trim());
        } catch (Throwable t) {
            Err.silent(t, "CodeInput.paste");
        }
    }

    /** 边打边判断，但只在内容真的变了才重画文字，输入框不闪。 */
    private void analyze(String text) {
        parsed = DeepParse.of(text);
        if (parsed.kind == DeepParse.NONE) {
            result.setText(L10n.tr(this, "等一段码或链接…", "等一段碼或連結…", "Waiting for a code or link…"));
            resultSub.setText("");
            openBtn.setText(L10n.tr(this, "打开", "打開", "Open"));
            openBtn.setEnabled(false);
            openBtn.setAlpha(0.45f);
            return;
        }
        result.setText(parsed.describe(this));
        openBtn.setEnabled(true);
        openBtn.setAlpha(1f);
        if (parsed.kind == DeepParse.PLAIN) {
            result.setText(L10n.tr(this, "普通文本，没有可跳转的内容。", "普通文字，沒有可跳轉的內容。",
                    "Plain text with nothing to open."));
            resultSub.setText(L10n.tr(this, "点「打开」只会把它复制走。", "點「打開」只會把它複製走。",
                    "Open just copies it."));
            openBtn.setText(L10n.tr(this, "复制", "複製", "Copy"));
            return;
        }
        if (parsed.kind == DeepParse.CARD) {
            resultSub.setText(L10n.tr(this, "打开后从云端拉这张名片。", "打開後從雲端拉這張名片。",
                    "Opens the card from the cloud."));
        } else if (parsed.kind == DeepParse.COL) {
            resultSub.setText(L10n.tr(this, "打开后从云端读这条公开合集；本机有同一份也会直接显示。",
                    "打開後從雲端讀這條公開合集；本機有同一份也會直接顯示。",
                    "Reads the public collection from the cloud; a local copy is used when present."));
        } else if (parsed.kind == DeepParse.WEB) {
            resultSub.setText(L10n.tr(this, "会用应用内浏览器打开，不跳出软件。", "會用應用內瀏覽器打開，不跳出軟體。",
                    "Opens in the in-app browser."));
        } else {
            resultSub.setText(L10n.tr(this, "会跳回主页面并照链接的意思打开。", "會跳回主頁面並照連結的意思打開。",
                    "Jumps back to the main page and follows the link."));
        }
        openBtn.setText(L10n.tr(this, "打开", "打開", "Open"));
    }
}
