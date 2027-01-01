package com.clearblue.furrygamehub.page;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.clearblue.furrygamehub.R;
import com.clearblue.furrygamehub.L10n;
import com.clearblue.furrygamehub.data.ProfileStore;
import com.clearblue.furrygamehub.ui.DefaultAvatar;
import com.clearblue.furrygamehub.ui.FlowLayout;
import com.clearblue.furrygamehub.ui.Palette;
import com.clearblue.furrygamehub.ui.Sheet;
import com.clearblue.furrygamehub.ui.Ui;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * 个人资料编辑：名称、简介、自定义标签、头像、背景图。
 *
 * 头像和背景图都走「相册选图 → 自己画裁剪框（拖动 + 双指缩放）→ 存成 PNG」，
 * 不依赖系统裁剪界面，也不用任何服务器。
 */
public final class ProfileEdit {

    public static final int REQ_AVATAR = 2007;
    public static final int REQ_BANNER = 2008;

    /** 头像按正方形存 640px，背景图按 2:1 存 1440×720。 */
    private static final int AVATAR_PX = 640;
    private static final int BANNER_W = 1440;
    private static final int BANNER_H = 720;

    private static Runnable pendingRefresh;
    private static int pendingKind;

    private ProfileEdit() {
    }

    // ---------------------------------------------------------------- 菜单

    public static void showMenu(final Activity a, final Palette p, final Runnable refresh) {
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, L10n.tr(a, "编辑个人资料", "編輯個人資料", "Edit profile")));
        body.addView(Sheet.note(a, p, L10n.tr(a, "只存在这台设备上，不会上传到任何地方。",
                "只存在這台裝置上，不會上傳到任何地方。",
                "Stored on this device only; nothing is uploaded.")));

        body.addView(nameRow(a, p, refresh));
        body.addView(bioRow(a, p, refresh));
        body.addView(tagRow(a, p, refresh));
        body.addView(picRow(a, p, refresh, true));
        body.addView(picRow(a, p, refresh, false));
        /* 有称号的人才看得到这一行：要不要在名字后面显示 */
        if (com.clearblue.furrygamehub.data.TitleStore.self(a).length() > 0) {
            body.addView(titleRow(a, p, refresh));
        }

        LinearLayout close = Sheet.row(a, p, L10n.tr(a, "完成", "完成", "Done"), null, p.textSub);
        final DialogHolder h = new DialogHolder();
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { h.dismiss(); }
        });
        body.addView(close);
        h.dialog = Sheet.show(a, p, body);
    }

    private static final class DialogHolder {
        android.app.Dialog dialog;
        void dismiss() {
            if (dialog != null) dialog.dismiss();
        }
    }

    private static LinearLayout nameRow(final Activity a, final Palette p, final Runnable refresh) {
        LinearLayout r = Sheet.row(a, p, L10n.tr(a, "名称", "名稱", "Name"),
                ProfileStore.name(a), p.text);
        r.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showName(a, p, refresh); }
        });
        return r;
    }

    private static LinearLayout bioRow(final Activity a, final Palette p, final Runnable refresh) {
        String bio = ProfileStore.bio(a);
        LinearLayout r = Sheet.row(a, p, L10n.tr(a, "简介", "簡介", "Bio"),
                bio.length() == 0 ? L10n.tr(a, "你还没有写简介", "你還沒有寫簡介", "No bio yet") : bio, p.text);
        r.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showBio(a, p, refresh); }
        });
        return r;
    }

    private static LinearLayout tagRow(final Activity a, final Palette p, final Runnable refresh) {
        List<String> tags = ProfileStore.tags(a);
        String sub = tags.isEmpty()
                ? L10n.tr(a, "还没加标签，可加多个", "還沒加標籤，可加多個", "No tags yet")
                : join(tags);
        LinearLayout r = Sheet.row(a, p, L10n.tr(a, "个人标签", "個人標籤", "Tags"), sub, p.text);
        r.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showTags(a, p, refresh); }
        });
        return r;
    }

    /** 「显示称号」开关：拿到称号的人自己决定要不要挂在名字后面。 */
    private static LinearLayout titleRow(final Activity a, final Palette p, final Runnable refresh) {
        boolean on = com.clearblue.furrygamehub.data.TitleStore.show(a);
        String mine = com.clearblue.furrygamehub.data.TitleStore.self(a);
        LinearLayout r = Sheet.row(a, p,
                L10n.tr(a, "显示称号", "顯示稱號", "Show title"),
                (on ? L10n.tr(a, "开 · 名字后面显示 ", "開 · 名字後面顯示 ", "On · shows ")
                        : L10n.tr(a, "关 · 只自己知道", "關 · 只自己知道", "Off · only you know"))
                        + (on ? mine : ""), p.text);
        r.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                com.clearblue.furrygamehub.data.TitleStore.setShow(a,
                        !com.clearblue.furrygamehub.data.TitleStore.show(a));
                com.clearblue.furrygamehub.data.CloudCard.autoSync(a);
                refresh.run();
                Sheet.dismissTop(a);
            }
        });
        return r;
    }

    private static LinearLayout picRow(final Activity a, final Palette p, final Runnable refresh, final boolean avatar) {
        String title = avatar ? L10n.tr(a, "头像", "頭像", "Avatar") : L10n.tr(a, "背景图", "背景圖", "Cover");
        boolean has = avatar ? ProfileStore.hasAvatar(a) : ProfileStore.hasBanner(a);
        String sub = has ? L10n.tr(a, "已自定义 · 点击更换或恢复默认", "已自訂 · 點擊更換或恢復預設",
                "Customised · tap to change or reset")
                : L10n.tr(a, "默认 · 点击从相册选图", "預設 · 點擊從相簿選圖",
                "Default · tap to pick an image");
        LinearLayout r = Sheet.row(a, p, title, sub, p.text);
        r.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showPicOptions(a, p, refresh, avatar); }
        });
        return r;
    }

    private static void showPicOptions(final Activity a, final Palette p, final Runnable refresh, final boolean avatar) {
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, avatar ? L10n.tr(a, "头像", "頭像", "Avatar")
                : L10n.tr(a, "背景图", "背景圖", "Cover")));
        body.addView(Sheet.note(a, p, L10n.tr(a, "选好图后可以拖动、双指缩放，挑出想要的那一块。",
                "選好圖後可以拖動、雙指縮放，挑出想要的那一塊。",
                "Drag and pinch after picking to choose the exact part.")));

        final DialogHolder h = new DialogHolder();
        LinearLayout pick = Sheet.row(a, p, L10n.tr(a, "从相册选图", "從相簿選圖", "Pick from gallery"), null, p.primary);
        pick.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                h.dismiss();
                startPick(a, avatar, refresh);
            }
        });
        body.addView(pick);

        boolean has = avatar ? ProfileStore.hasAvatar(a) : ProfileStore.hasBanner(a);
        if (has) {
            LinearLayout reset = Sheet.row(a, p, L10n.tr(a, "恢复默认", "恢復預設", "Reset to default"), null, p.textSub);
            reset.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (avatar) ProfileStore.clearAvatar(a); else ProfileStore.clearBanner(a);
                    h.dismiss();
                    if (refresh != null) refresh.run();
                }
            });
            body.addView(reset);
        }
        LinearLayout cancel = Sheet.row(a, p, L10n.tr(a, "取消", "取消", "Cancel"), null, p.textSub);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { h.dismiss(); }
        });
        body.addView(cancel);
        h.dialog = Sheet.show(a, p, body);
    }

    /** 个人页行内按钮：直接进相册选头像，不弹任何选项窗。 */
    public static void pickAvatar(Activity a, Runnable refresh) {
        startPick(a, true, refresh);
    }

    /** 引导页用：直接进相册选背景图。 */
    public static void pickBanner(Activity a, Runnable refresh) {
        startPick(a, false, refresh);
    }

    /** 个人页行内按钮：直接进相册选背景图。 */
    public static void pickCover(Activity a, Runnable refresh) {
        startPick(a, false, refresh);
    }

    private static void startPick(Activity a, boolean avatar, Runnable refresh) {
        pendingRefresh = refresh;
        pendingKind = avatar ? 1 : 2;
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("image/*");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            a.startActivityForResult(i, avatar ? REQ_AVATAR : REQ_BANNER);
        } catch (Throwable t) {
            Toast.makeText(a, L10n.tr(a, "打不开相册", "打不開相簿", "Cannot open gallery"), Toast.LENGTH_SHORT).show();
        }
    }

    // ------------------------------------------------------------ 文字编辑

    public static void showName(final Activity a, final Palette p, final Runnable refresh) {
        final DialogHolder h = new DialogHolder();
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, L10n.tr(a, "改个名字", "改個名字", "Change name")));
        body.addView(Sheet.note(a, p, L10n.tr(a, "默认就是你的 ID，可以改成任意称呼。",
                "預設就是你的 ID，可以改成任意稱呼。",
                "Defaults to your ID; you can use any name.")));
        final EditText input = field(a, p, ProfileStore.name(a), L10n.tr(a, "例如：清蓝", "例如：清藍", "e.g. ClearBlue"));
        limit(input, 24);
        body.addView(input, fieldLp(a));
        LinearLayout save = Sheet.row(a, p, L10n.tr(a, "保存", "儲存", "Save"), null, p.primary);
        save.setOnClickListener(Ui.onceTap(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String v2 = input.getText() == null ? "" : input.getText().toString();
                ProfileStore.setName(a, v2);
                h.dismiss();
                if (refresh != null) refresh.run();
            }
        }));
        body.addView(save);
        /* 改成乱七八糟之后想退回 ID，不用手打一遍 */
        LinearLayout reset = Sheet.row(a, p, L10n.tr(a, "恢复默认（用我的 ID）", "恢復預設（用我的 ID）",
                "Reset to my ID"), null, p.textSub);
        reset.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                ProfileStore.resetName(a);
                h.dismiss();
                if (refresh != null) refresh.run();
            }
        });
        body.addView(reset);
        body.addView(cancelRow(a, p, h));
        h.dialog = Sheet.show(a, p, body);
    }

    public static void showBio(final Activity a, final Palette p, final Runnable refresh) {
        final DialogHolder h = new DialogHolder();
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, L10n.tr(a, "写点什么", "寫點什麼", "Write a bio")));
        body.addView(Sheet.note(a, p, L10n.tr(a, "最多 200 字，可以换行；中英文与常规标点都能用，表情和花体符号会被去掉。",
                "最多 200 字，可以換行；中英文與常規標點都能用，表情和花體符號會被去掉。",
                "Up to 200 characters, line breaks allowed; Chinese, English and normal punctuation are fine, emoji and decorative symbols are removed.")));
        final EditText input = field(a, p, ProfileStore.bio(a), L10n.tr(a, "你还没有写简介", "你還沒有寫簡介", "No bio yet"));
        input.setSingleLine(false);
        input.setMinLines(3);
        input.setGravity(Gravity.TOP | Gravity.START);
        input.setHorizontallyScrolling(false);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        input.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_NONE);
        limitLen(input, 200);
        body.addView(input, fieldLp(a));
        LinearLayout save = Sheet.row(a, p, L10n.tr(a, "保存", "儲存", "Save"), null, p.primary);
        save.setOnClickListener(Ui.onceTap(new View.OnClickListener() {
            @Override public void onClick(View v) {
                ProfileStore.setBio(a, input.getText() == null ? "" : input.getText().toString());
                h.dismiss();
                if (refresh != null) refresh.run();
            }
        }));
        body.addView(save);
        LinearLayout clear = Sheet.row(a, p, L10n.tr(a, "清空简介", "清空簡介", "Clear bio"), null, p.textSub);
        clear.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                ProfileStore.setBio(a, "");
                h.dismiss();
                if (refresh != null) refresh.run();
            }
        });
        body.addView(clear);
        body.addView(cancelRow(a, p, h));
        h.dialog = Sheet.show(a, p, body);
    }

    public static void showTags(final Activity a, final Palette p, final Runnable refresh) {
        final DialogHolder h = new DialogHolder();
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, L10n.tr(a, "个人标签", "個人標籤", "Tags")));
        body.addView(Sheet.note(a, p, L10n.tr(a, "想打几个打几个，最多 12 个；点标签上的 × 删除。",
                "想打幾個打幾個，最多 12 個；點標籤上的 × 刪除。",
                "Add as many as you like (max 12); tap × to remove.")));

        final List<String> current = new ArrayList<String>(ProfileStore.tags(a));
        /* 每个标签一行：左边胶囊（点 × 删除），右边七个色点（六色 + 恢复默认）。
           底色直接写进 ProfileStore，保存标签时一并生效。 */
        final LinearLayout rows = Ui.col(a);
        final Runnable redraw = new Runnable() {
            @Override public void run() {
                rows.removeAllViews();
                if (current.isEmpty()) {
                    rows.addView(Ui.tv(a, L10n.tr(a, "还没有标签", "還沒有標籤", "No tags yet"), 12, p.textSub, false));
                    return;
                }
                for (int i = 0; i < current.size(); i++) {
                    final int idx = i;
                    final String name = current.get(i);
                    LinearLayout row = Ui.row(a);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setPadding(0, Ui.dp(a, 5), 0, Ui.dp(a, 5));

                    TextView chip = chipView(a, p, name + "  ×", true, ProfileStore.tagColor(a, name));
                    chip.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            ProfileStore.setTagColor(a, name, 0);
                            current.remove(idx);
                            run();
                        }
                    });
                    row.addView(chip);
                    row.addView(Ui.hspacer(a, 10));

                    for (int c = 0; c < TAG_COLORS.length + 1; c++) {
                        final int color = c == 0 ? 0 : TAG_COLORS[c - 1];
                        View dot = new View(a);
                        GradientDrawable dg = new GradientDrawable();
                        dg.setShape(GradientDrawable.OVAL);
                        dg.setColor(color == 0 ? p.chipBg : color);
                        dg.setStroke(Ui.dp(a, 1), ProfileStore.tagColor(a, name) == color ? p.text : p.divider);
                        dot.setBackground(dg);
                        dot.setOnClickListener(new View.OnClickListener() {
                            @Override public void onClick(View v) {
                                ProfileStore.setTagColor(a, name, color);
                                run();
                            }
                        });
                        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(
                                Ui.dp(a, 18), Ui.dp(a, 18));
                        dotLp.rightMargin = Ui.dp(a, 6);
                        row.addView(dot, dotLp);
                    }
                    /* 第八个点：直接从个人页背景图上取主色，省得自己对着色卡猜 */
                    final int picked = Tint.fromBanner(a, p.chipBg);
                    View tint = new View(a);
                    GradientDrawable tg = new GradientDrawable();
                    tg.setShape(GradientDrawable.OVAL);
                    tg.setColor(picked);
                    tg.setStroke(Ui.dp(a, 1), ProfileStore.tagColor(a, name) == picked ? p.text : p.divider);
                    tint.setBackground(tg);
                    tint.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            ProfileStore.setTagColor(a, name, picked);
                            run();
                        }
                    });
                    LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                            Ui.dp(a, 18), Ui.dp(a, 18));
                    row.addView(tint, tlp);
                    rows.addView(row);
                }
                ProfileStore.setTags(a, current);
            }
        };
        redraw.run();
        android.widget.ScrollView tagScroll = new android.widget.ScrollView(a);
        tagScroll.setVerticalScrollBarEnabled(false);
        LinearLayout flowWrap = Ui.col(a);
        flowWrap.setPadding(0, Ui.dp(a, 10), 0, Ui.dp(a, 4));
        flowWrap.addView(rows);
        tagScroll.addView(flowWrap);
        body.addView(tagScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(a, 250)));

        final EditText input = field(a, p, "", L10n.tr(a, "输入一个标签，回车添加", "輸入一個標籤，Enter 加入", "Type a tag and press enter"));
        input.setSingleLine(true);
        limit(input, 12);
        input.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override public boolean onEditorAction(TextView v, int actionId, android.view.KeyEvent e) {
                String s = ProfileStore.clean(v.getText() == null ? "" : v.getText().toString(), 12);
                if (s.length() == 0) return true;
                if (current.size() >= 12) {
                    Toast.makeText(a, L10n.tr(a, "最多 12 个标签", "最多 12 個標籤", "Up to 12 tags"), Toast.LENGTH_SHORT).show();
                } else {
                    current.add(s.length() > 12 ? s.substring(0, 12) : s);
                    redraw.run();
                }
                v.setText("");
                return true;
            }
        });
        body.addView(input, fieldLp(a));

        LinearLayout add = Sheet.row(a, p, L10n.tr(a, "添加", "加入", "Add"), null, p.primary);
        add.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String s = ProfileStore.clean(input.getText() == null ? "" : input.getText().toString(), 12);
                if (s.length() == 0) return;
                if (current.size() >= 12) {
                    Toast.makeText(a, L10n.tr(a, "最多 12 个标签", "最多 12 個標籤", "Up to 12 tags"), Toast.LENGTH_SHORT).show();
                    return;
                }
                current.add(s.length() > 12 ? s.substring(0, 12) : s);
                input.setText("");
                redraw.run();
            }
        });
        body.addView(add);

        LinearLayout save = Sheet.row(a, p, L10n.tr(a, "保存", "儲存", "Save"), null, p.primary);
        save.setOnClickListener(Ui.onceTap(new View.OnClickListener() {
            @Override public void onClick(View v) {
                ProfileStore.setTags(a, current);
                h.dismiss();
                if (refresh != null) refresh.run();
            }
        }));
        body.addView(save);
        body.addView(cancelRow(a, p, h));
        h.dialog = Sheet.show(a, p, body, Sheet.heightDp(a, 0.82f));
    }

    /** 个人页上用的标签胶囊。 */
    public static TextView chipView(Activity a, Palette p, String text, boolean removable) {
        return chipView(a, p, text, removable, 0);
    }

    /** color 为 0 时用主题默认底色，否则用标签自选的底色。 */
    public static TextView chipView(Activity a, Palette p, String text, boolean removable, int color) {
        TextView t = Ui.tv(a, text, 11.5f, color == 0 ? (removable ? p.textSub : p.chipText) : 0xFFFFFFFF, false);
        t.setPadding(Ui.dp(a, 11), Ui.dp(a, 6), Ui.dp(a, 11), Ui.dp(a, 6));
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(Ui.dp(a, 11));
        g.setColor(color == 0 ? p.chipBg : color);
        if (removable && color == 0) {
            g.setStroke(Ui.dp(a, 1), p.divider);
        }
        t.setBackground(g);
        return t;
    }

    /** 标签可选底色：六种常规色 + 恢复默认。 */
    /** 从背景图里取一个「能当标签底色」的颜色：平均色往白里兑一点，深底也不会糊。 */
    static final class Tint {
        static int fromBanner(android.content.Context c, int fallback) {
            java.io.File f = ProfileStore.bannerFile(c);
            if (f == null || !f.isFile()) return fallback;
            try {
                android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
                o.inJustDecodeBounds = false;
                o.inSampleSize = 8;
                android.graphics.Bitmap b = android.graphics.BitmapFactory.decodeFile(f.getPath(), o);
                if (b == null) return fallback;
                long r = 0, g = 0, bl = 0;
                int n = 0;
                /* 一次性把像素拷成数组再算：Bitmap.getPixel 每次都过一次 JNI，
                   双层循环逐个取在低端机上就是几百毫秒的主线程卡顿（点「背景取色」那一下）。
                   getPixels 一次拷完，剩下的全在 Java 里跑。 */
                int w = b.getWidth(), h = b.getHeight();
                if (w <= 0 || h <= 0) { b.recycle(); return fallback; }
                int[] px = new int[w * h];
                b.getPixels(px, 0, w, 0, 0, w, h);
                for (int y = 0; y < h; y += 3) {
                    int row = y * w;
                    for (int x = 0; x < w; x += 3) {
                        int v = px[row + x];
                        r += (v >> 16) & 0xFF;
                        g += (v >> 8) & 0xFF;
                        bl += v & 0xFF;
                        n++;
                    }
                }
                b.recycle();
                if (n == 0) return fallback;
                int ar = (int) (r / n), ag = (int) (g / n), ab = (int) (bl / n);
                /* 兑白 45%：保证跟页面底色里的文字仍有对比 */
                ar = (int) (ar * 0.55f + 255 * 0.45f);
                ag = (int) (ag * 0.55f + 255 * 0.45f);
                ab = (int) (ab * 0.55f + 255 * 0.45f);
                return android.graphics.Color.rgb(ar, ag, ab);
            } catch (Throwable t) {
                return fallback;
            }
        }
    }

    public static final int[] TAG_COLORS = new int[]{
            0xFF16B98C, 0xFF3B82F6, 0xFF8B5CF6, 0xFFEC4899, 0xFFF59E0B, 0xFF64748B};

    /** 输入框：实时剔除非常规符号并卡长度。 */
    /** 只限长度、不改内容：语音输入时输入法还在拼字就不动，避免文字重复与光标乱跳。 */
    static void limitLen(final EditText e, final int max) {
        e.addTextChangedListener(new TextWatcher() {
            private boolean busy;
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) {
                if (busy || s == null) return;
                if (android.view.inputmethod.BaseInputConnection.getComposingSpanStart(s) >= 0) return;
                if (com.clearblue.furrygamehub.ktext.Grapheme.count(s) <= max) return;
                busy = true;
                /* 按码点截：直接 subSequence 会把 emoji 切成半个，界面显示成方块/乱码 */
                e.setText(com.clearblue.furrygamehub.ktext.Grapheme.safeCut(s, max));
                e.setSelection(e.getText().length());
                busy = false;
            }
        });
    }

    static void limit(final EditText e, final int max) {
        e.addTextChangedListener(new TextWatcher() {
            private boolean busy;
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) {
                if (busy) return;
                if (s != null && android.view.inputmethod.BaseInputConnection.getComposingSpanStart(s) >= 0) return;
                String raw = s == null ? "" : s.toString();
                String clean = ProfileStore.clean(raw, max);
                if (!clean.equals(raw)) {
                    busy = true;
                    e.setText(clean);
                    e.setSelection(Math.min(clean.length(), e.getText() == null ? 0 : e.getText().length()));
                    busy = false;
                }
            }
        });
    }


    /** 写/改一条推荐语：200 字以内，非常规符号会被自动剔除。 */
    public static void showRecNote(final Activity a, final Palette p, final String type,
                                  final int index, final String title, final Runnable refresh) {
        final DialogHolder h = new DialogHolder();
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, L10n.tr(a, "推荐这个条目", "推薦這個條目", "Recommend this")));
        body.addView(Sheet.note(a, p, title));
        body.addView(Sheet.note(a, p, L10n.tr(a, "推荐语最多 200 字，只能用常规文字与标点。",
                "推薦語最多 200 字，只能用常規文字與標點。",
                "Up to 200 characters of ordinary text and punctuation.")));
        final EditText input = field(a, p, ProfileStore.recDesc(a, type, index),
                L10n.tr(a, "说说你为什么推荐它", "說說你為什麼推薦它", "Why do you recommend it"));
        input.setSingleLine(false);
        input.setMinLines(3);
        input.setGravity(Gravity.TOP | Gravity.START);
        input.setHorizontallyScrolling(false);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        input.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_NONE);
        limitLen(input, 200);
        body.addView(input, fieldLp(a));

        LinearLayout save = Sheet.row(a, p, L10n.tr(a, "保存推荐", "儲存推薦", "Save pick"), null, p.primary);
        save.setOnClickListener(Ui.onceTap(new View.OnClickListener() {
            @Override public void onClick(View v) {
                ProfileStore.putRec(a, type, index, title, input.getText() == null ? "" : input.getText().toString());
                h.dismiss();
                if (refresh != null) refresh.run();
            }
        }));
        body.addView(save);
        if (ProfileStore.hasRec(a, type, index)) {
            LinearLayout del = Sheet.row(a, p, L10n.tr(a, "删除这条推荐", "刪除這條推薦", "Remove this pick"),
                    null, p.textSub);
            del.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    ProfileStore.removeRec(a, type, index);
                    h.dismiss();
                    if (refresh != null) refresh.run();
                }
            });
            body.addView(del);
        }
        body.addView(cancelRow(a, p, h));
        h.dialog = Sheet.show(a, p, body);
    }

    private static LinearLayout cancelRow(final Activity a, final Palette p, final DialogHolder h) {
        LinearLayout cancel = Sheet.row(a, p, L10n.tr(a, "取消", "取消", "Cancel"), null, p.textSub);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { h.dismiss(); }
        });
        return cancel;
    }

    private static EditText field(Activity a, Palette p, String text, String hint) {
        EditText e = new EditText(a);
        e.setText(text);
        e.setHint(hint);
        e.setTextSize(15);
        e.setTextColor(p.text);
        e.setHintTextColor(p.textSub);
        return e;
    }

    private static LinearLayout.LayoutParams fieldLp(Activity a) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(a, 6);
        return lp;
    }

    private static String join(List<String> list) {
        StringBuilder b = new StringBuilder();
        for (String s : list) {
            if (b.length() > 0) b.append(" · ");
            b.append(s);
        }
        return b.toString();
    }

    // ------------------------------------------------------------ 选图与裁剪

    /** MainActivity 收到结果后转发；处理过返回 true。 */
    public static boolean onResult(final Activity a, int requestCode, int resultCode, Intent data) {
        if (requestCode != REQ_AVATAR && requestCode != REQ_BANNER) return false;
        final boolean avatar = requestCode == REQ_AVATAR;
        if (resultCode != Activity.RESULT_OK || data == null || data.getData() == null) {
            pendingRefresh = null;
            return true;
        }
        Uri uri = data.getData();
        final Bitmap src = decode(a, uri, avatar ? 1600 : 2000);
        if (src == null) {
            Toast.makeText(a, L10n.tr(a, "这张图读不出来，换一张试试", "這張圖讀不出來，換一張試試",
                    "Cannot read that image, try another one"), Toast.LENGTH_SHORT).show();
            return true;
        }
        showCrop(a, src, avatar);
        return true;
    }

    private static Bitmap decode(Context c, Uri uri, int maxSide) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            InputStream in = c.getContentResolver().openInputStream(uri);
            BitmapFactory.decodeStream(in, null, o);
            if (in != null) in.close();
            int scale = 1;
            int big = Math.max(o.outWidth, o.outHeight);
            while (big / scale > maxSide) scale *= 2;
            BitmapFactory.Options o2 = new BitmapFactory.Options();
            o2.inSampleSize = scale;
            InputStream in2 = c.getContentResolver().openInputStream(uri);
            Bitmap b = BitmapFactory.decodeStream(in2, null, o2);
            if (in2 != null) in2.close();
            return b;
        } catch (Throwable t) {
            return null;
        }
    }

    /** 全屏裁剪浮层：拖动 + 双指缩放，框内就是最终结果。 */
    private static void showCrop(final Activity a, final Bitmap src, final boolean avatar) {
        ViewGroup host0 = null;
        if (a instanceof com.clearblue.furrygamehub.core.MainActivity) {
            host0 = ((com.clearblue.furrygamehub.core.MainActivity) a).overlayHost();
        }
        if (host0 == null) {
            android.view.View decor = a.findViewById(android.R.id.content);
            if (decor instanceof ViewGroup) host0 = (ViewGroup) decor;
        }
        final ViewGroup host = host0;
        if (host == null) return;

        final FrameLayout layer = new FrameLayout(a);
        layer.setBackgroundColor(0xF2000000);
        layer.setClickable(true);

        final float aspect = avatar ? 1f : 2f;
        final CropView crop = new CropView(a, src, aspect);
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        layer.addView(crop, clp);

        // 顶部标题
        TextView title = Ui.tv(a, avatar ? L10n.tr(a, "裁剪头像", "裁剪頭像", "Crop avatar")
                : L10n.tr(a, "裁剪背景图", "裁剪背景圖", "Crop cover"), 16, 0xFFFFFFFF, true);
        title.setShadowLayer(Ui.dp(a, 4), 0, Ui.dp(a, 1), 0x99000000);
        FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.gravity = Gravity.TOP | Gravity.START;
        tlp.leftMargin = Ui.dp(a, 20);
        tlp.topMargin = Ui.dp(a, 26);
        layer.addView(title, tlp);

        TextView hint = Ui.tv(a, L10n.tr(a, "拖动移动 · 双指缩放", "拖動移動 · 雙指縮放", "Drag to move · pinch to zoom"),
                11.5f, 0xCCFFFFFF, false);
        FrameLayout.LayoutParams hlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.gravity = Gravity.TOP | Gravity.START;
        hlp.leftMargin = Ui.dp(a, 20);
        hlp.topMargin = Ui.dp(a, 52);
        layer.addView(hint, hlp);

        // 底部按钮
        LinearLayout bar = Ui.row(a);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(Ui.dp(a, 16), Ui.dp(a, 10), Ui.dp(a, 16), Ui.dp(a, 16));

        TextView cancel = pill(a, L10n.tr(a, "取消", "取消", "Cancel"), 0x33FFFFFF, 0xFFFFFFFF);
        TextView ok = pill(a, L10n.tr(a, "确定", "確定", "Done"), 0xFFFFFFFF, 0xFF111111);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(0, Ui.dp(a, 46), 1f);
        bar.addView(cancel, blp);
        LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(Ui.dp(a, 10), 1);
        bar.addView(new View(a), gap);
        LinearLayout.LayoutParams blp2 = new LinearLayout.LayoutParams(0, Ui.dp(a, 46), 1f);
        bar.addView(ok, blp2);

        FrameLayout.LayoutParams blpp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blpp.gravity = Gravity.BOTTOM;
        blpp.bottomMargin = Ui.dp(a, 6);
        layer.addView(bar, blpp);

        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                remove(host, layer);
                pendingRefresh = null;
                pendingKind = 0;
            }
        });
        ok.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Bitmap out = crop.crop(avatar ? AVATAR_PX : BANNER_W, avatar ? AVATAR_PX : BANNER_H);
                boolean saved = false;
                if (out != null) {
                    saved = save(a, out, avatar);
                    out.recycle();
                }
                remove(host, layer);
                Runnable r = pendingRefresh;
                pendingRefresh = null;
                pendingKind = 0;
                if (saved) {
                    if (r != null) r.run();
                    Toast.makeText(a, L10n.tr(a, "已更新", "已更新", "Updated"), Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(a, L10n.tr(a, "保存失败，换一张试试", "儲存失敗，換一張試試",
                            "Could not save, try another image"), Toast.LENGTH_SHORT).show();
                }
            }
        });

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        host.addView(layer, lp);
    }

    private static void remove(ViewGroup host, View layer) {
        try { host.removeView(layer); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "ProfileEdit"); }
    }

    private static TextView pill(Activity a, String text, int bgColor, int textColor) {
        TextView t = Ui.tv(a, text, 14.5f, textColor, true);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        t.setBackground(Ui.bg(a, bgColor, 23f));
        return t;
    }

    private static boolean save(Activity a, Bitmap bmp, boolean avatar) {
        File f = avatar ? ProfileStore.avatarFile(a) : ProfileStore.bannerFile(a);
        FileOutputStream out = null;
        try {
            File d = f.getParentFile();
            if (d != null && !d.exists()) d.mkdirs();
            out = new FileOutputStream(f);
            bmp.compress(Bitmap.CompressFormat.PNG, 92, out);
            out.flush();
            out.close();
            out = null;
            if (avatar) ProfileStore.bumpAvatar(a); else ProfileStore.bumpBanner(a);
            com.clearblue.furrygamehub.data.CloudCard.autoSync(a);
            return f.isFile() && f.length() > 512;
        } catch (Throwable t) {
            return false;
        } finally {
            if (out != null) try { out.close(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "ProfileEdit"); }
        }
    }

    /** 背景图：按屏幕宽度取样，够铺满就行，不整张读进内存。 */
    public static Bitmap bannerBitmap(Context c, int targetW) {
        File f = ProfileStore.bannerFile(c);
        if (!f.isFile()) return null;
        int want = targetW > 0 ? targetW : c.getResources().getDisplayMetrics().widthPixels;
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getAbsolutePath(), o);
        int scale = 1;
        while (o.outWidth / scale > want * 2) scale *= 2;
        BitmapFactory.Options o2 = new BitmapFactory.Options();
        o2.inSampleSize = scale;
        return BitmapFactory.decodeFile(f.getAbsolutePath(), o2);
    }

    public static Bitmap avatarBitmap(Context c) {
        return com.clearblue.furrygamehub.ui.Img.avatar(c, ProfileStore.avatarFile(c));
    }

    // ------------------------------------------------------------- 裁剪视图

    static final class CropView extends View {

        private final Bitmap bmp;
        private final float aspect;
        private final Matrix m = new Matrix();
        private final RectF frame = new RectF();
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Paint dim = new Paint();
        private final Paint border = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float baseScale = 1f;
        private float minScale = 1f;
        private float maxScale = 6f;
        private float lastX, lastY;
        private int activePointer = -1;
        private ScaleGestureDetector pinch;
        private boolean sized;

        CropView(Activity a, Bitmap bmp, float aspect) {
            super(a);
            this.bmp = bmp;
            this.aspect = aspect;
            dim.setColor(0xAA000000);
            border.setStyle(Paint.Style.STROKE);
            border.setStrokeWidth(Ui.dp(a, 2));
            border.setColor(0xFFFFFFFF);
            pinch = new ScaleGestureDetector(a, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                @Override public boolean onScale(ScaleGestureDetector d) {
                    float[] v = new float[9];
                    m.getValues(v);
                    float cur = v[0];
                    float want = Math.max(minScale, Math.min(maxScale, cur * d.getScaleFactor()));
                    float k = want / cur;
                    m.postScale(k, k, d.getFocusX(), d.getFocusY());
                    clamp();
                    invalidate();
                    return true;
                }
            });
        }

        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            super.onSizeChanged(w, h, ow, oh);
            if (sized || w == 0 || h == 0) return;
            sized = true;
            float padX = Ui.dp(getContext(), 22);
            float availW = w - padX * 2;
            float availH = h - Ui.dp(getContext(), 170);
            float fw = availW;
            float fh = fw / aspect;
            if (fh > availH) {
                fh = availH;
                fw = fh * aspect;
            }
            float left = (w - fw) / 2f;
            float top = (h - fh) / 2f - Ui.dp(getContext(), 6);
            frame.set(left, top, left + fw, top + fh);

            float sx = fw / bmp.getWidth();
            float sy = fh / bmp.getHeight();
            baseScale = Math.max(sx, sy);
            minScale = baseScale;
            maxScale = baseScale * 6f;
            m.reset();
            m.postScale(baseScale, baseScale);
            m.postTranslate(frame.centerX() - bmp.getWidth() * baseScale / 2f,
                    frame.centerY() - bmp.getHeight() * baseScale / 2f);
            clamp();
        }

        /** 图片不能离开裁剪框：任意方向都要盖满。 */
        private void clamp() {
            float[] v = new float[9];
            m.getValues(v);
            float dx = 0, dy = 0;
            float imgL = v[2];
            float imgT = v[5];
            float imgR = imgL + bmp.getWidth() * v[0];
            float imgB = imgT + bmp.getHeight() * v[4];
            if (imgL > frame.left) dx = frame.left - imgL;
            if (imgR < frame.right) dx = frame.right - imgR;
            if (imgT > frame.top) dy = frame.top - imgT;
            if (imgB < frame.bottom) dy = frame.bottom - imgB;
            if (dx != 0 || dy != 0) m.postTranslate(dx, dy);
        }

        /** 无障碍：TalkBack 只认 performClick；裁剪手势在 onTouchEvent 里处理，这里只补无障碍入口。 */
        @Override public boolean performClick() {
            return super.performClick();
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            pinch.onTouchEvent(e);
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    activePointer = e.getPointerId(0);
                    lastX = e.getX();
                    lastY = e.getY();
                    break;
                case MotionEvent.ACTION_POINTER_DOWN:
                    activePointer = -1;
                    break;
                case MotionEvent.ACTION_MOVE: {
                    if (e.getPointerCount() > 1 || pinch.isInProgress()) break;
                    int idx = e.findPointerIndex(activePointer);
                    if (idx < 0) idx = 0;
                    float x = e.getX(idx), y = e.getY(idx);
                    m.postTranslate(x - lastX, y - lastY);
                    lastX = x;
                    lastY = y;
                    clamp();
                    invalidate();
                    break;
                }
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    activePointer = -1;
                    break;
            }
            return true;
        }

        @Override protected void onDraw(Canvas c) {
            super.onDraw(c);
            c.drawBitmap(bmp, m, paint);
            c.drawRect(0, 0, getWidth(), frame.top, dim);
            c.drawRect(0, frame.bottom, getWidth(), getHeight(), dim);
            c.drawRect(0, frame.top, frame.left, frame.bottom, dim);
            c.drawRect(frame.right, frame.top, getWidth(), frame.bottom, dim);
            c.drawRect(frame, border);
        }

        Bitmap crop(int outW, int outH) {
            try {
                float[] v = new float[9];
                m.getValues(v);
                float sc = v[0];
                float left = (frame.left - v[2]) / sc;
                float top = (frame.top - v[5]) / sc;
                float w = frame.width() / sc;
                float h = frame.height() / sc;
                int x = Math.max(0, Math.round(left));
                int y = Math.max(0, Math.round(top));
                int rw = Math.round(w);
                int rh = Math.round(h);
                if (x + rw > bmp.getWidth()) rw = bmp.getWidth() - x;
                if (y + rh > bmp.getHeight()) rh = bmp.getHeight() - y;
                if (rw <= 0 || rh <= 0) return null;
                Bitmap part = Bitmap.createBitmap(bmp, x, y, rw, rh);
                Bitmap out = Bitmap.createScaledBitmap(part, outW, outH, true);
                if (part != out) part.recycle();
                return out;
            } catch (Throwable t) {
                return null;
            }
        }
    }
}
