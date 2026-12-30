package com.clearblue.furrygamehub.page;

import android.app.Activity;
import android.content.ClipData;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.provider.MediaStore;
import android.view.DragEvent;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.clearblue.furrygamehub.L10n;
import com.clearblue.furrygamehub.data.PhotoStore;
import com.clearblue.furrygamehub.ui.FlowLayout;
import com.clearblue.furrygamehub.ui.Palette;
import com.clearblue.furrygamehub.ui.Pages;
import com.clearblue.furrygamehub.ui.Sheet;
import com.clearblue.furrygamehub.ui.Ui;

import java.io.File;
import java.util.List;

/**
 * 个人页的「精选图片」：一块卡片，最多 5 格。
 * 空格点一下从相册挑图（压到 1 MB 以内，带幂等水印）；
 * 有图的格子点开能看大图、改描述、换一张、用作名片背景、删掉；
 * 长按能调顺序。
 */
public final class PhotoPicks {

    public static final int REQ = 2009;
    /** 批量选图：一次挑多张，按空格顺序填进去。 */
    public static final int REQ_MULTI = 2010;

    private static int pendingSlot;
    private static Runnable pendingRefresh;

    private PhotoPicks() {
    }

    private static String tr(Activity a, String zh, String tw, String en) {
        return L10n.tr(a, zh, tw, en);
    }

    public static View card(Activity a, Palette p, Runnable refresh) {
        LinearLayout box = Ui.col(a);
        box.setPadding(Ui.dp(a, 16), Ui.dp(a, 14), Ui.dp(a, 14), Ui.dp(a, 14));
        box.setBackground(Ui.panelBg(a, p, 18f));

        LinearLayout head = Ui.row(a);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(Ui.tv(a, tr(a, "精选图片", "精選圖片", "Highlights"), 14, p.text, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView batch = pill(a, p, tr(a, "批量导入", "批次匯入", "Batch import"), 0x1A0E9F8A, p.primary,
                new Runnable() {
                    @Override public void run() { pickMany(a, refresh); }
                });
        batch.setTextSize(11f);
        batch.setPadding(Ui.dp(a, 10), Ui.dp(a, 6), Ui.dp(a, 10), Ui.dp(a, 6));
        head.addView(batch);
        head.addView(Ui.tv(a, PhotoStore.count(a) + "/" + PhotoStore.MAX, 11.5f, p.primary, true));
        box.addView(head);

        TextView note = Ui.tv(a, tr(a, "最多 5 张，每张不超过 1 MB；点空格加图，长按调顺序",
                        "最多 5 張，每張不超過 1 MB；點空格加圖，長按調順序",
                        "Up to 5 images, each under 1 MB; tap a slot to add, long-press to reorder"),
                10.5f, p.textSub);
        note.setPadding(0, Ui.dp(a, 3), 0, Ui.dp(a, 8));
        box.addView(note);

        int side = slotSide(a);
        FlowLayout flow = new FlowLayout(a, Ui.dp(a, 8), Ui.dp(a, 8));
        final List<Integer> slots = PhotoStore.slots(a);
        for (final int slot : slots) {
            LinearLayout outer = Ui.col(a);
            LinearLayout cell = Ui.col(a);
            ImageView iv = new ImageView(a);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setImageBitmap(thumb(PhotoStore.file(a, slot), side));
            GradientDrawable g = new GradientDrawable();
            g.setColor(0xFFEDF3F3);
            g.setCornerRadius(Ui.dp(a, 12));
            iv.setBackground(g);
            iv.setClipToOutline(true);
            cell.addView(iv, new LinearLayout.LayoutParams(side, side));
            cell.setLayoutParams(new ViewGroup.LayoutParams(side, side));
            /* 新春风格下给每格套一圈朱砂细边：跟宣纸底配，平铺时不至于糊成一片 */
            if (com.clearblue.furrygamehub.ui.SpringStyle.on(a)) {
                GradientDrawable rim = new GradientDrawable();
                rim.setColor(0x00000000);
                rim.setCornerRadius(Ui.dp(a, 14));
                rim.setStroke(Ui.dp(a, 1.5f), 0x66C0392B);
                cell.setBackground(rim);
            }
            cell.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { open(a, p, slot, refresh); }
            });
            /* 长按拖到别的格子上松手就是换位；想按菜单排就去点开那张图里的「排序」 */
            cell.setOnLongClickListener(new View.OnLongClickListener() {
                @Override public boolean onLongClick(View v) {
                    ClipData clip = ClipData.newPlainText("fgh-photo", String.valueOf(slot));
                    View.DragShadowBuilder shadow = new View.DragShadowBuilder(v);
                    try {
                        /* startDragAndDrop 是 7.0（API 24）起；5.x/6.x 退回老 startDrag。 */
                        if (android.os.Build.VERSION.SDK_INT >= 24) {
                            v.startDragAndDrop(clip, shadow, slot, 0);
                        } else {
                            v.startDrag(clip, shadow, slot, 0);
                        }
                    } catch (Throwable t) {
                        orderSheet(a, p, slot, refresh);
                    }
                    return true;
                }
            });
            cell.setOnDragListener(new View.OnDragListener() {
                @Override public boolean onDrag(View v, DragEvent ev) {
                    int act = ev.getAction();
                    if (act == DragEvent.ACTION_DRAG_STARTED) {
                        v.setAlpha(0.75f);
                        return true;
                    }
                    if (act == DragEvent.ACTION_DRAG_ENDED) {
                        v.setAlpha(1f);
                        return true;
                    }
                    if (act == DragEvent.ACTION_DRAG_ENTERED) {
                        v.setAlpha(0.55f);
                        return true;
                    }
                    if (act == DragEvent.ACTION_DRAG_EXITED) {
                        v.setAlpha(1f);
                        return true;
                    }
                    if (act == DragEvent.ACTION_DROP) {
                        v.setAlpha(1f);
                        try {
                            int from = ev.getLocalState() instanceof Integer
                                    ? (Integer) ev.getLocalState() : -1;
                            if (from > 0 && from != slot) {
                                int to = PhotoStore.slots(a).indexOf(slot);
                                PhotoStore.moveTo(a, from, Math.max(0, to));
                                refreshNow(refresh);
                                Toast.makeText(a, tr(a, "顺序已换", "順序已換", "Order changed"),
                                        Toast.LENGTH_SHORT).show();
                            }
                        } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PhotoPicks"); }
                        return true;
                    }
                    return true;
                }
            });
            Ui.glassPress(a, cell);
            outer.addView(cell);
            if (PhotoStore.hidden(a, slot)) {
                TextView priv = Ui.tv(a, tr(a, "仅自己可见", "僅自己可見", "Private"), 9, p.primary, true);
                priv.setPadding(0, Ui.dp(a, 3), 0, 0);
                outer.addView(priv, new LinearLayout.LayoutParams(side, ViewGroup.LayoutParams.WRAP_CONTENT));
            } else if (!PhotoStore.onCard(a, slot)) {
                TextView mine = Ui.tv(a, tr(a, "仅个人页", "僅個人頁", "Profile only"), 9, p.textSub, false);
                mine.setPadding(0, Ui.dp(a, 3), 0, 0);
                outer.addView(mine, new LinearLayout.LayoutParams(side, ViewGroup.LayoutParams.WRAP_CONTENT));
            }
            String cap = PhotoStore.desc(a, slot);
            if (cap.trim().length() > 0) {
                TextView cv = Ui.tv(a, cap.trim(), 9.5f, p.textSub);
                cv.setMaxLines(2);
                cv.setEllipsize(android.text.TextUtils.TruncateAt.END);
                cv.setPadding(0, Ui.dp(a, 3), 0, 0);
                outer.addView(cv, new LinearLayout.LayoutParams(side, ViewGroup.LayoutParams.WRAP_CONTENT));
            }
            flow.addView(outer);
        }
        /* 只留一个「+」，位置就在末尾：点哪儿都是追加到后面，不做假的指定格 */
        if (slots.size() < PhotoStore.MAX) {
            LinearLayout add = new LinearLayout(a);
            add.setGravity(Gravity.CENTER);
            GradientDrawable g = new GradientDrawable();
            g.setColor(0x00000000);
            g.setCornerRadius(Ui.dp(a, 12));
            g.setStroke(Ui.dp(a, 1), 0x66A8BEBE);
            add.setBackground(g);
            TextView plus = Ui.tv(a, "+", 22, p.textSub, false);
            plus.setGravity(Gravity.CENTER);
            add.addView(plus);
            add.setLayoutParams(new ViewGroup.LayoutParams(side, side));
            add.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { pick(a, 0, refresh); }
            });
            Ui.glassPress(a, add);
            flow.addView(add);
        }
        box.addView(flow);

        /* 水印样式：管理层强制时锁成双角，这里只显示状态 */
        if (slots.size() > 0) {
            final boolean force = PhotoStore.forced(a);
            LinearLayout srow = Ui.row(a);
            srow.setGravity(Gravity.CENTER_VERTICAL);
            TextView lab = Ui.tv(a, tr(a, "水印", "浮水印", "Watermark"), 11, p.textSub);
            lab.setPadding(0, Ui.dp(a, 10), Ui.dp(a, 8), 0);
            srow.addView(lab);
            FlowLayout chips = new FlowLayout(a, Ui.dp(a, 6), Ui.dp(a, 6));
            String[] names = new String[]{tr(a, "双角", "雙角", "Both"), tr(a, "仅右下", "僅右下", "Bottom only"),
                    tr(a, "不加水印", "不加浮水印", "Off")};
            for (int i = 0; i < 3; i++) {
                final int style = 2 - i;
                final TextView chip = Ui.tv(a, names[i], 11,
                        PhotoStore.effectiveStyle(a) == style ? p.primary : p.textSub,
                        PhotoStore.effectiveStyle(a) == style);
                chip.setPadding(Ui.dp(a, 10), Ui.dp(a, 5), Ui.dp(a, 10), Ui.dp(a, 5));
                GradientDrawable cg = new GradientDrawable();
                cg.setCornerRadius(Ui.dp(a, 14));
                cg.setColor(PhotoStore.effectiveStyle(a) == style ? 0x2200B894 : 0x0F000000);
                chip.setBackground(cg);
                chip.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        if (force) {
                            Toast.makeText(a, tr(a, "管理层已经统一开启水印，改不了",
                                    "管理層已經統一開啟浮水印，改不了",
                                    "Watermark is enforced by the admin"), Toast.LENGTH_SHORT).show();
                            return;
                        }
                        PhotoStore.setStyle(a, style);
                        Toast.makeText(a, style == 0
                                        ? tr(a, "已关掉水印，只对之后新加的图生效", "已關掉浮水印，只對之後新加的圖生效",
                                        "Watermark off; applies to newly added images")
                                        : tr(a, "水印样式已改", "浮水印樣式已改", "Watermark style updated"),
                                Toast.LENGTH_SHORT).show();
                        refreshNow(refresh);
                    }
                });
                chips.addView(chip);
            }
            srow.addView(chips);
            srow.setPadding(0, Ui.dp(a, 6), 0, 0);
            box.addView(srow);
            if (force) {
                TextView fn = Ui.tv(a, tr(a, "管理层已统一开启，所有人都是双角水印。",
                        "管理層已統一開啟，所有人都是雙角浮水印。",
                        "The admin enforces the two-corner watermark for everyone."), 10, p.textSub);
                fn.setPadding(0, Ui.dp(a, 3), 0, 0);
                box.addView(fn);
            }
        }

        long total = 0;
        for (int s : slots) total += PhotoStore.bytes(a, s);
        if (slots.size() > 0) {
            TextView used = Ui.tv(a, tr(a, "已用 ", "已用 ", "Using ")
                            + (total >= 1024 * 1024
                            ? String.format(java.util.Locale.US, "%.1f MB", total / 1048576f)
                            : Math.max(1, total / 1024) + " KB"),
                    10, p.textSub);
            used.setPadding(0, Ui.dp(a, 8), 0, 0);
            box.addView(used);
        }
        return box;
    }

    /** 格子边长跟着屏宽走：窄屏也放得下一行三格。 */
    private static int slotSide(Activity a) {
        int w = a.getResources().getDisplayMetrics().widthPixels;
        return Math.max(Ui.dp(a, 52), Math.min(Ui.dp(a, 66), (int) (w * 0.14f)));
    }

    /** 长按：调顺序，顺手给个快捷入口。 */
    private static void orderSheet(final Activity a, final Palette p, final int slot, final Runnable refresh) {
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, tr(a, "这张图", "這張圖", "This image")));
        body.addView(Sheet.note(a, p, tr(a, "第 " + (PhotoStore.slots(a).indexOf(slot) + 1)
                        + " 张 · 发布顺序就是这里的顺序",
                "第 " + (PhotoStore.slots(a).indexOf(slot) + 1) + " 張 · 發布順序就是這裡的順序",
                "Number " + (PhotoStore.slots(a).indexOf(slot) + 1)
                        + " · publish order matches this order")));

        body.addView(action(a, p, tr(a, "移到最前", "移到最前", "Move to front"), new Runnable() {
            @Override public void run() {
                PhotoStore.moveFirst(a, slot);
                Sheet.dismissTop(a);
                refreshNow(refresh);
            }
        }));
        body.addView(action(a, p, tr(a, "前移一位", "前移一位", "Move up"), new Runnable() {
            @Override public void run() {
                PhotoStore.move(a, slot, -1);
                Sheet.dismissTop(a);
                refreshNow(refresh);
            }
        }));
        body.addView(action(a, p, tr(a, "后移一位", "後移一位", "Move down"), new Runnable() {
            @Override public void run() {
                PhotoStore.move(a, slot, 1);
                Sheet.dismissTop(a);
                refreshNow(refresh);
            }
        }));
        body.addView(action(a, p, tr(a, "移到最后", "移到最後", "Move to end"), new Runnable() {
            @Override public void run() {
                PhotoStore.moveLast(a, slot);
                Sheet.dismissTop(a);
                refreshNow(refresh);
            }
        }));
        Sheet.show(a, p, body);
    }

    private static View action(Activity a, Palette p, String text, final Runnable run) {
        LinearLayout r = Ui.row(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(Ui.dp(a, 2), Ui.dp(a, 12), Ui.dp(a, 2), Ui.dp(a, 12));
        r.addView(Ui.tv(a, text, 14, p.text), new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { run.run(); }
        });
        Ui.glassPress(a, r);
        return r;
    }

    /** 点某一格：大图 + 描述 + 换/删/当名片背景。 */
    private static void open(final Activity a, final Palette p, final int slot, final Runnable refresh) {
        LinearLayout body = Sheet.body(a, p);
        int idx = PhotoStore.slots(a).indexOf(slot) + 1;
        body.addView(Sheet.title(a, p, tr(a, "第 " + idx + " 张精选图", "第 " + idx + " 張精選圖",
                "Image " + idx)));

        com.clearblue.furrygamehub.ui.ZoomImageView big =
                new com.clearblue.furrygamehub.ui.ZoomImageView(a);
        android.util.DisplayMetrics sm = a.getResources().getDisplayMetrics();
        int maxH = (int) (Math.min(sm.heightPixels, sm.widthPixels * 1.4f) * 0.46f);
        big.setImageBitmap(thumb(PhotoStore.file(a, slot), Math.max(Ui.dp(a, 480), sm.widthPixels)));
        body.addView(big, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(Ui.dp(a, 180), maxH)));
        TextView hint = Ui.tv(a, tr(a, "双指捏合看细节 · 双击回正", "雙指捏合看細節 · 雙擊回正",
                "Pinch to zoom · double-tap to reset"), 10, p.textSub);
        hint.setPadding(0, Ui.dp(a, 2), 0, 0);
        body.addView(hint);

        final EditText cap = new EditText(a);
        cap.setText(PhotoStore.desc(a, slot));
        cap.setHint(tr(a, "给这张图写点描述，最多 100 字", "給這張圖寫點描述，最多 100 字",
                "Describe this image, up to 100 characters"));
        cap.setTextSize(13);
        cap.setTextColor(p.text);
        cap.setHintTextColor(0x80A0B0B0);
        cap.setBackgroundColor(0x00000000);
        cap.setMaxLines(3);
        cap.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        cap.setPadding(0, Ui.dp(a, 8), 0, Ui.dp(a, 8));
        final TextView counter = Ui.tv(a, "", 10.5f, p.textSub);
        counter.setGravity(Gravity.END);
        final Runnable countUp = new Runnable() {
            @Override public void run() {
                int n = cap.getText().toString().trim().length();
                counter.setText(Math.min(n, PhotoStore.DESC_MAX) + "/" + PhotoStore.DESC_MAX);
            }
        };
        cap.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c2, int af) { }
            @Override public void onTextChanged(CharSequence s, int st, int b, int c2) { }
            @Override public void afterTextChanged(android.text.Editable e) {
                String t = e.toString();
                if (com.clearblue.furrygamehub.ktext.Grapheme.count(t) > PhotoStore.DESC_MAX) {
                    cap.setText(com.clearblue.furrygamehub.ktext.Grapheme.safeCut(t, PhotoStore.DESC_MAX));
                    cap.setSelection(Math.min(PhotoStore.DESC_MAX, cap.getText().length()));
                    return;
                }
                countUp.run();
            }
        });
        countUp.run();
        LinearLayout capBox = Ui.col(a);
        capBox.setPadding(0, Ui.dp(a, 6), 0, 0);
        capBox.addView(cap);
        capBox.addView(counter);
        body.addView(capBox);

        TextView size = Ui.tv(a, Math.max(1, PhotoStore.bytes(a, slot) / 1024) + " KB",
                10, p.textSub);
        size.setPadding(0, Ui.dp(a, 2), 0, Ui.dp(a, 4));
        body.addView(size);

        FlowLayout btns = new FlowLayout(a, Ui.dp(a, 8), Ui.dp(a, 8));
        btns.addView(pill(a, p, tr(a, "保存描述", "保存描述", "Save text"), p.primary, 0xFFFFFFFF,
                new Runnable() {
                    @Override public void run() {
                        PhotoStore.setDesc(a, slot, cap.getText().toString());
                        Toast.makeText(a, tr(a, "描述已保存", "描述已保存", "Description saved"),
                                Toast.LENGTH_SHORT).show();
                    }
                }));
        btns.addView(pill(a, p, tr(a, "换一张", "換一張", "Replace"), 0x2200B894, p.primary,
                new Runnable() {
                    @Override public void run() {
                        Sheet.dismissTop(a);
                        pick(a, slot, refresh);
                    }
                }));
        btns.addView(pill(a, p, tr(a, "用作名片背景", "用作名片背景", "Use as card cover"), 0x1A4A90D9,
                        0xFF2C6FB5, new Runnable() {
                    @Override public void run() {
                        boolean ok = setAsCover(a, slot);
                        Toast.makeText(a, ok
                                        ? tr(a, "已用作名片背景，稍后自动上传", "已用作名片背景，稍後自動上傳",
                                        "Set as your card cover; uploading shortly")
                                        : tr(a, "这张图读不出来", "這張圖讀不出來", "Cannot read it"),
                                Toast.LENGTH_SHORT).show();
                        if (ok) {
                            Sheet.dismissTop(a);
                            refreshNow(refresh);
                        }
                    }
                }));
        btns.addView(pill(a, p, PhotoStore.hidden(a, slot)
                        ? tr(a, "改成公开", "改成公開", "Make public")
                        : tr(a, "改成私密", "改成私密", "Make private"), 0x1A4A90D9, 0xFF2C6FB5,
                new Runnable() {
                    @Override public void run() {
                        boolean next = !PhotoStore.hidden(a, slot);
                        PhotoStore.setHidden(a, slot, next);
                        Toast.makeText(a, next
                                        ? tr(a, "这张只在自己页显示", "這張只在自己頁顯示",
                                        "This one stays on your page only")
                                        : tr(a, "这张会随名片公开", "這張會隨名片公開",
                                        "This one will be shown on your card"),
                                Toast.LENGTH_SHORT).show();
                        Sheet.dismissTop(a);
                        refreshNow(refresh);
                    }
                }));
        /* 第二档：这张要不要上名片（「仅自己可见」才是哪都不传） */
        if (!PhotoStore.hidden(a, slot)) {
            btns.addView(pill(a, p, PhotoStore.onCard(a, slot)
                            ? tr(a, "名片上也显示（点一下改成只在个人页）", "名片上也顯示（點一下改成只在個人頁）",
                            "Shown on card too (tap to keep it on your page only)")
                            : tr(a, "只在个人页显示（点一下改成名片也显示）", "只在個人頁顯示（點一下改成名片也顯示）",
                            "Your page only (tap to also show it on the card)"),
                    Ui.tint(a, 0x1A16B98C),
                    com.clearblue.furrygamehub.ui.SpringStyle.on(a)
                            ? com.clearblue.furrygamehub.ui.SpringStyle.accent(a) : 0xFF0E8F6B,
                    new Runnable() {
                        @Override public void run() {
                            boolean next = !PhotoStore.onCard(a, slot);
                            PhotoStore.setOnCard(a, slot, next);
                            Toast.makeText(a, next
                                            ? tr(a, "这张也会出现在名片上", "這張也會出現在名片上",
                                            "This one now shows on your card")
                                            : tr(a, "这张只留在个人页，名片上不出现", "這張只留在個人頁，名片上不出現",
                                            "This one stays on your page and is not uploaded"),
                                    Toast.LENGTH_SHORT).show();
                            Sheet.dismissTop(a);
                            refreshNow(refresh);
                        }
                    }));
        }
        btns.addView(pill(a, p, tr(a, "排序", "排序", "Order"), 0x14000000, p.text, new Runnable() {
            @Override public void run() {
                orderSheet(a, p, slot, refresh);
            }
        }));
        btns.addView(pill(a, p, tr(a, "删掉", "刪掉", "Remove"), 0x22FF5A5A, 0xFFD93B3B,
                new Runnable() {
                    @Override public void run() {
                        confirmDelete(a, p, slot, refresh);
                    }
                }));
        body.addView(btns);
        Sheet.show(a, p, body);
    }

    /** 删图要二次确认：一手滑删掉五张里的图很难补。 */
    private static void confirmDelete(final Activity a, final Palette p, final int slot,
                                      final Runnable refresh) {
        Sheet.dismissTop(a);
        LinearLayout body = Sheet.body(a, p);
        body.addView(Sheet.title(a, p, tr(a, "删掉这张？", "刪掉這張？", "Remove this image?")));
        body.addView(Sheet.note(a, p, tr(a, "图片和它的描述都会删掉，别的图不受影响。",
                "圖片和它的描述都會刪掉，別的圖不受影響。",
                "The image and its caption are deleted; other images stay.")));
        FlowLayout row = new FlowLayout(a, Ui.dp(a, 8), Ui.dp(a, 8));
        row.addView(pill(a, p, tr(a, "取消", "取消", "Cancel"), 0x14000000, p.text, new Runnable() {
            @Override public void run() { Sheet.dismissTop(a); }
        }));
        row.addView(pill(a, p, tr(a, "确定删掉", "確定刪掉", "Remove"), 0x22FF5A5A, 0xFFD93B3B,
                new Runnable() {
                    @Override public void run() {
                        PhotoStore.remove(a, slot);
                        Sheet.dismissTop(a);
                        refreshNow(refresh);
                    }
                }));
        body.addView(row);
        Sheet.show(a, p, body);
    }

    /** 把这张图裁成 2:1 存成名片背景（不动个人页那张）。 */
    private static boolean setAsCover(Activity a, int slot) {
        try {
            Bitmap src = com.clearblue.furrygamehub.ui.Img.decodeSampled(
                    PhotoStore.file(a, slot), 1440);
            if (src == null) return false;
            int w = Math.min(1440, src.getWidth());
            int h = Math.max(1, Math.round(w / 2f));
            float scale = Math.max(w / (float) src.getWidth(), h / (float) src.getHeight());
            int sw = Math.max(1, Math.round(w / scale));
            int sh = Math.max(1, Math.round(h / scale));
            int x = Math.max(0, (src.getWidth() - sw) / 2);
            int y = Math.max(0, (src.getHeight() - sh) / 2);
            Bitmap crop = Bitmap.createBitmap(src, x, y, Math.min(sw, src.getWidth() - x),
                    Math.min(sh, src.getHeight() - y));
            File f = com.clearblue.furrygamehub.data.ProfileStore.bannerFile(a);
            File parent = f.getParentFile();
            if (parent != null && !parent.exists()) parent.mkdirs();
            java.io.FileOutputStream out = new java.io.FileOutputStream(f);
            crop.compress(Bitmap.CompressFormat.PNG, 92, out);
            out.flush();
            out.close();
            com.clearblue.furrygamehub.data.ProfileStore.bumpBanner(a);
            com.clearblue.furrygamehub.data.CloudCard.autoSync(a);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private static TextView pill(Activity a, Palette p, String text, int bg, int fg, final Runnable run) {
        TextView t = Ui.tv(a, text, 12.5f, fg, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(Ui.dp(a, 14), Ui.dp(a, 9), Ui.dp(a, 14), Ui.dp(a, 9));
        t.setBackground(Ui.bg(a, bg, 20f));
        t.setSingleLine(true);
        t.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { run.run(); }
        });
        return t;
    }

    /** 批量导入：一次挑多张，能填几个填几个，超出的直接告诉用户没地方放。 */
    public static void pickMany(Activity a, Runnable refresh) {
        int free = PhotoStore.MAX - PhotoStore.count(a);
        if (free <= 0) {
            Toast.makeText(a, tr(a, "已经有 5 张了，先删一张再加", "已經有 5 張了，先刪一張再加",
                    "Already 5 images; remove one first"), Toast.LENGTH_SHORT).show();
            return;
        }
        pendingRefresh = refresh;
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.setType("image/*");
        i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            a.startActivityForResult(Intent.createChooser(i,
                    tr(a, "选几张图（最多 5 张）", "選幾張圖（最多 5 張）", "Pick images (up to 5)")), REQ_MULTI);
        } catch (Throwable t) {
            Toast.makeText(a, tr(a, "这台设备没有可用的相册", "這台裝置沒有可用的相簿",
                    "No gallery app available"), Toast.LENGTH_SHORT).show();
        }
    }

    public static void pick(Activity a, int slot, Runnable refresh) {
        if (slot == 0 && PhotoStore.full(a)) {
            Toast.makeText(a, tr(a, "已经有 5 张了，先删一张再加", "已經有 5 張了，先刪一張再加",
                    "Already 5 images; remove one first"), Toast.LENGTH_SHORT).show();
            return;
        }
        pendingSlot = slot;
        pendingRefresh = refresh;
        Intent i = new Intent(Intent.ACTION_PICK);
        /* setType 放在 URI 之后会把 data 清掉，必须一次定死 */
        i.setDataAndType(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/*");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            a.startActivityForResult(i, REQ);
        } catch (Throwable t) {
            Intent i2 = new Intent(Intent.ACTION_GET_CONTENT);
            i2.setType("image/*");
            try {
                a.startActivityForResult(Intent.createChooser(i2,
                        tr(a, "选一张图", "選一張圖", "Pick an image")), REQ);
            } catch (Throwable ignored) {
                Toast.makeText(a, tr(a, "这台设备没有可用的相册", "這台裝置沒有可用的相簿",
                        "No gallery app available"), Toast.LENGTH_SHORT).show();
            }
        }
    }

    public static boolean onResult(final Activity a, int requestCode, int resultCode, Intent data) {
        if (requestCode == REQ_MULTI) {
            final Runnable refresh = pendingRefresh;
            pendingRefresh = null;
            if (resultCode != Activity.RESULT_OK || data == null) return true;
            final java.util.List<Uri> uris = new java.util.ArrayList<Uri>();
            try {
                ClipData clip = data.getClipData();
                if (clip != null) {
                    for (int i = 0; i < clip.getItemCount(); i++) {
                        Uri u = clip.getItemAt(i).getUri();
                        if (u != null) uris.add(u);
                    }
                } else if (data.getData() != null) {
                    uris.add(data.getData());
                }
            } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PhotoPicks"); }
            if (uris.isEmpty()) return true;
            new Thread(new Runnable() {
                @Override public void run() {
                    int ok = 0, full = 0, bad = 0;
                    for (Uri u : uris) {
                        if (PhotoStore.full(a)) { full++; continue; }
                        Bitmap b = read(a, u);
                        if (b == null || !PhotoStore.add(a, b)) { bad++; continue; }
                        ok++;
                    }
                    final int fOk = ok, fFull = full, fBad = bad;
                    a.runOnUiThread(new Runnable() {
                        @Override public void run() {
                            StringBuilder m = new StringBuilder();
                            m.append(tr(a, "导入 ", "匯入 ", "Imported ")).append(fOk).append(tr(a, " 张", " 張", ""));
                            if (fFull > 0) m.append(tr(a, "，", "，", ", ")).append(fFull)
                                    .append(tr(a, " 张没位置放", " 張沒位置放", " dropped: no free slot"));
                            if (fBad > 0) m.append(tr(a, "，", "，", ", ")).append(fBad)
                                    .append(tr(a, " 张读不出或超 1 MB", " 張讀不出或超 1 MB", " unreadable or over 1 MB"));
                            Toast.makeText(a, m.toString(), Toast.LENGTH_LONG).show();
                            refreshNow(refresh);
                        }
                    });
                }
            }).start();
            return true;
        }
        if (requestCode != REQ) return false;
        if (resultCode != Activity.RESULT_OK || data == null || data.getData() == null) {
            pendingSlot = 0;
            pendingRefresh = null;
            return true;
        }
        final Uri uri = data.getData();
        final int slot = pendingSlot;
        final Runnable refresh = pendingRefresh;
        pendingSlot = 0;
        pendingRefresh = null;
        new Thread(new Runnable() {
            @Override public void run() {
                final Bitmap src = read(a, uri);
                final boolean ok;
                if (src == null) ok = false;
                else if (slot > 0) ok = PhotoStore.replace(a, slot, src);
                else ok = PhotoStore.add(a, src);
                a.runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (!ok) {
                            Toast.makeText(a, tr(a, "这张图读不出来，或压不到 1 MB 以内，换一张试试",
                                    "這張圖讀不出來，或壓不到 1 MB 以內，換一張試試",
                                    "Cannot read it, or it will not fit under 1 MB; try another"),
                                    Toast.LENGTH_SHORT).show();
                        } else {
                            Toast.makeText(a, tr(a, "加好了", "加好了", "Added"), Toast.LENGTH_SHORT).show();
                        }
                        refreshNow(refresh);
                    }
                });
            }
        }).start();
        return true;
    }

    private static void refreshNow(Runnable refresh) {
        if (refresh != null) {
            try { refresh.run(); } catch (Throwable ignored) { com.clearblue.furrygamehub.core.Err.silent(ignored, "PhotoPicks"); }
        }
    }

    private static Bitmap read(Activity a, Uri uri) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            java.io.InputStream in = a.getContentResolver().openInputStream(uri);
            BitmapFactory.decodeStream(in, null, o);
            if (in != null) in.close();
            int scale = 1;
            int big = Math.max(o.outWidth, o.outHeight);
            while (big / scale > 1600) scale *= 2;
            BitmapFactory.Options o2 = new BitmapFactory.Options();
            o2.inSampleSize = scale;
            java.io.InputStream in2 = a.getContentResolver().openInputStream(uri);
            Bitmap b = BitmapFactory.decodeStream(in2, null, o2);
            if (in2 != null) in2.close();
            return b;
        } catch (Throwable t) {
            return null;
        }
    }

    private static Bitmap thumb(File f, int side) {
        try {
            if (f == null || !f.isFile()) return null;
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(f.getAbsolutePath(), o);
            int scale = 1;
            int big = Math.max(o.outWidth, o.outHeight);
            while (big / scale > Math.max(side, 240)) scale *= 2;
            BitmapFactory.Options o2 = new BitmapFactory.Options();
            o2.inSampleSize = scale;
            return BitmapFactory.decodeFile(f.getAbsolutePath(), o2);
        } catch (Throwable t) {
            return null;
        }
    }
}
