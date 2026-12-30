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
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;

/**
 * 名片二维码独立页：大图 + 保存 + 分享 + 复制深链，还能顺手开扫一扫。
 *
 * 以前二维码只在两张弹层里露脸（名片页的一个小角、个人页的一条链接弹层），
 * 想「打开就要一张大码」得点两三次、还得先滚到那一行。线下交换名片时这个路径太长，
 * 所以单独开一页；桌面长按图标的「我的二维码」也直接落到这里。
 *
 * 主题跟全站一致：薄荷用页面底色、新春铺宣纸、玻璃套真实壁纸。
 */
public class CardQrActivity extends Activity {

    public static final String EXTRA_ID = "id";
    public static final String EXTRA_NAME = "name";

    private Palette p;
    private String cardId;

    public static void open(Activity from, String id, String name) {
        try {
            Intent i = new Intent(from, CardQrActivity.class);
            i.putExtra(EXTRA_ID, id);
            i.putExtra(EXTRA_NAME, name);
            from.startActivity(i);
        } catch (Throwable t) {
            Err.silent(t, "CardQrActivity.open");
        }
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        p = Palette.of(this);
        String id = getIntent() == null ? null : getIntent().getStringExtra(EXTRA_ID);
        String name = getIntent() == null ? null : getIntent().getStringExtra(EXTRA_NAME);
        if (id == null || id.length() == 0) {
            try { id = ProfileStore.id(this); } catch (Throwable t) { id = ""; }
        }
        if (name == null || name.length() == 0) {
            try { name = ProfileStore.name(this); } catch (Throwable t) { name = ""; }
        }
        cardId = id == null ? "" : id;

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
            @Override public void onClick(View v) { QrScanActivity.open(CardQrActivity.this); }
        });
        bar.addView(scan);
        col.addView(bar);

        TextView title = Ui.tv(this, L10n.tr(this, "名片二维码", "名片二維碼", "Card QR"), 24, p.text, true);
        title.setPadding(0, Ui.dp(this, 10), 0, 0);
        col.addView(title);
        TextView note = Ui.tv(this, L10n.tr(this,
                        "对方用相机或这里的扫一扫对一下，就直接进这张名片，不用手输 ID。",
                        "對方用相機或這裡的掃一掃對一下，就直接進這張名片，不用手輸 ID。",
                        "Scanning it opens this card directly — no ID typing."),
                12, p.textSub);
        note.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 14));
        col.addView(note);

        if (cardId.length() == 0) {
            TextView tip = Ui.tv(this, L10n.tr(this,
                            "还没有本机账号 ID。先去「用户」页完成注册，才会生成自己的名片码。",
                            "還沒有本機帳號 ID。先去「使用者」頁完成註冊，才會產生自己的名片碼。",
                            "No local account ID yet. Register on the Users tab first and your card code appears here."),
                    12.5f, p.textSub);
            tip.setPadding(0, Ui.dp(this, 10), 0, 0);
            col.addView(tip);
            setContentView(page);
        com.clearblue.furrygamehub.ui.GlassLayer.attach(this);
            GlassPages.legibleTree(this, p, page);
            return;
        }

        final String link = CloudCardActivity.deepLink(cardId);

        /* 二维码：白底，四周留白，屏宽一半左右最舒服；小屏也不会把按钮挤下去 */
        int px = Math.min(Ui.dp(this, 260), Math.max(Ui.dp(this, 170),
                (int) (getResources().getDisplayMetrics().widthPixels * 0.52f)));
        Bitmap qr = QrCode.make(link, px);
        LinearLayout wrap = new LinearLayout(this);
        wrap.setGravity(Gravity.CENTER);
        wrap.setPadding(Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10));
        wrap.setBackground(Ui.bg(this, 0xFFFFFFFF, 18));
        if (qr != null) {
            ImageView iv = new ImageView(this);
            iv.setImageBitmap(qr);
            iv.setAdjustViewBounds(true);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            wrap.addView(iv, new LinearLayout.LayoutParams(px, px));
        } else {
            wrap.addView(Ui.tv(this, L10n.tr(this, "二维码没能生成", "二維碼沒能產生", "QR not generated"),
                    12, 0xFF333333));
        }
        LinearLayout wrapRow = new LinearLayout(this);
        wrapRow.setGravity(Gravity.CENTER);
        wrapRow.addView(wrap);
        col.addView(wrapRow);

        TextView who = Ui.tv(this, (name == null || name.length() == 0 ? cardId : name + " · " + cardId),
                13, p.text, true);
        who.setGravity(Gravity.CENTER);
        who.setPadding(0, Ui.dp(this, 12), 0, 0);
        col.addView(who);
        TextView ln = Ui.tv(this, link, 11, p.textSub);
        ln.setGravity(Gravity.CENTER);
        ln.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 10));
        col.addView(ln);

        final TextView out = Ui.tv(this, "", 11.5f, p.textSub);
        out.setGravity(Gravity.CENTER);
        out.setPadding(0, Ui.dp(this, 6), 0, 0);
        col.addView(out);

        final File cached = QrShare.savePng(this, cardId, link);

        col.addView(btn(L10n.tr(this, "保存图片", "儲存圖片", "Save image"), true, new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (cached == null) {
                    out.setText(L10n.tr(CardQrActivity.this, "保存失败：这台手机的存储暂时不可写。",
                            "儲存失敗：這台手機的儲存暫時不可寫。",
                            "Save failed: storage is not writable right now."));
                    return;
                }
                out.setText(L10n.tr(CardQrActivity.this, "已写入应用缓存：" + cached.getAbsolutePath(),
                        "已寫入應用快取：" + cached.getAbsolutePath(),
                        "Saved in app cache: " + cached.getAbsolutePath()));
            }
        }));
        col.addView(btn(L10n.tr(this, "分享图片", "分享圖片", "Share image"), false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean ok = QrShare.share(CardQrActivity.this, cached, link,
                        L10n.tr(CardQrActivity.this, "分享名片二维码", "分享名片二維碼", "Share card QR"));
                if (!ok) {
                    out.setText(L10n.tr(CardQrActivity.this, "这台手机没有能接收图片的应用。",
                            "這台手機沒有能接收圖片的應用。", "No app here accepts images."));
                }
            }
        }));
        col.addView(btn(L10n.tr(this, "复制深链", "複製深鏈", "Copy link"), false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                Plugins.copyToClipboard(CardQrActivity.this, link, R.string.link_copied);
                out.setText(L10n.tr(CardQrActivity.this, "深链已复制，粘贴到聊天里对方点开也是这张名片。",
                        "深鏈已複製，貼到聊天裡對方點開也是這張名片。",
                        "Link copied — opening it lands on this card too."));
            }
        }));
        col.addView(btn(L10n.tr(this, "打开这张名片", "打開這張名片", "Open this card"), false,
                new View.OnClickListener() {
                    @Override public void onClick(View v) { CloudCardActivity.open(CardQrActivity.this, cardId); }
                }));

        setContentView(page);
        GlassPages.legibleTree(this, p, page);
    }

    private TextView btn(String s, boolean primary, View.OnClickListener l) {
        TextView t = Ui.tv(this, s, 14.5f, primary ? (GlassStyle.on(this) ? p.primary : 0xFFFFFFFF) : p.text, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(Ui.dp(this, 16), Ui.dp(this, 13), Ui.dp(this, 16), Ui.dp(this, 13));
        t.setBackground(primary
                ? (GlassStyle.on(this) ? GlassStyle.row(this, p.primary) : Ui.bg(this, p.primary, 14))
                : Ui.bg(this, p.surfaceAlt, 14));
        if (primary && GlassStyle.on(this)) t.setTextColor(p.primary);
        t.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 8);
        t.setLayoutParams(lp);
        return t;
    }
}
