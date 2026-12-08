package com.winlator.execompat;

import android.content.Context;

import com.winlator.core.FileUtils;
import com.winlator.inputcontrols.ControlsProfile;
import com.winlator.inputcontrols.InputControlsManager;

import java.io.File;

/**
 * 1.4.0054：旧按键层（InputControlsView 的 .icp 配置）——标准虚拟按键布局。
 *
 * 与新手势面板无关：这里按常见虚拟按键/游戏手柄的排版来放，铺满整屏、左右手分区：
 *   左上：ESC TAB ENTER BKSP SHIFT CTRL ALT F1
 *   左中：数字 1–5
 *   左下：WASD 十字（W 上、A 左、S 下、D 右）
 *   右下：鼠标左键 / 右键 / 中键 / 滚轮上 / 滚轮下
 *   底部中：宽空格
 * 默认在启动成功后直接显示。
 */
public final class LegacyPad {

    public static final int PROFILE_ID = 21;
    private static final String PROFILE_NAME = "EXECompat 标准 v2";

    private LegacyPad() {}

    public static ControlsProfile ensure(Context context, InputControlsManager manager, int width, int height) {
        try {
            File file = ControlsProfile.getProfileFile(context, PROFILE_ID);
            String json = build(width, height);
            String old = file.isFile() ? FileUtils.readString(file) : null;
            if (old == null || !old.contains(PROFILE_NAME)) {
                FileUtils.writeString(file, json);
            }
            ControlsProfile profile = manager.getProfile(PROFILE_ID);
            if (profile != null && profile.getElements().isEmpty()) {
                FileUtils.writeString(file, json);
                profile = manager.getProfile(PROFILE_ID);
            }
            return profile;
        }
        catch (Throwable t) {
            return null;
        }
    }

    private static String build(int width, int height) {
        StringBuilder sb = new StringBuilder();
        sb.append("{\"id\":").append(PROFILE_ID)
          .append(",\"name\":\"").append(PROFILE_NAME).append("\"")
          .append(",\"cursorSpeed\":1,\"elements\":[");
        boolean first = true;

        // 顶排功能键（y≈0.10）
        first = add(sb, first, width, height, "KEY_ESC", 0.05f, 0.10f, 1.1f);
        first = add(sb, first, width, height, "KEY_TAB", 0.13f, 0.10f, 1.1f);
        first = add(sb, first, width, height, "KEY_ENTER", 0.21f, 0.10f, 1.1f);
        first = add(sb, first, width, height, "KEY_BKSP", 0.29f, 0.10f, 1.1f);
        first = add(sb, first, width, height, "KEY_SHIFT_L", 0.39f, 0.10f, 1.1f);
        first = add(sb, first, width, height, "KEY_CTRL_L", 0.47f, 0.10f, 1.1f);
        first = add(sb, first, width, height, "KEY_ALT_L", 0.55f, 0.10f, 1.1f);
        first = add(sb, first, width, height, "KEY_F1", 0.63f, 0.10f, 1.1f);

        // 数字排（y≈0.30）
        first = add(sb, first, width, height, "KEY_1", 0.05f, 0.30f, 1.1f);
        first = add(sb, first, width, height, "KEY_2", 0.13f, 0.30f, 1.1f);
        first = add(sb, first, width, height, "KEY_3", 0.21f, 0.30f, 1.1f);
        first = add(sb, first, width, height, "KEY_4", 0.29f, 0.30f, 1.1f);
        first = add(sb, first, width, height, "KEY_5", 0.37f, 0.30f, 1.1f);

        // 左下 WASD 十字（y 0.52–0.90）
        first = add(sb, first, width, height, "KEY_W", 0.13f, 0.52f, 1.25f);
        first = add(sb, first, width, height, "KEY_A", 0.05f, 0.70f, 1.25f);
        first = add(sb, first, width, height, "KEY_S", 0.13f, 0.88f, 1.25f);
        first = add(sb, first, width, height, "KEY_D", 0.21f, 0.70f, 1.25f);

        // 右下鼠标组：滚轮上/下、左键、右键、中键
        first = add(sb, first, width, height, "MOUSE_SCROLL_UP", 0.73f, 0.52f, 1.1f);
        first = add(sb, first, width, height, "MOUSE_LEFT_BUTTON", 0.88f, 0.52f, 1.35f);
        first = add(sb, first, width, height, "MOUSE_SCROLL_DOWN", 0.73f, 0.70f, 1.1f);
        first = add(sb, first, width, height, "MOUSE_RIGHT_BUTTON", 0.88f, 0.70f, 1.35f);
        first = add(sb, first, width, height, "MOUSE_MIDDLE_BUTTON", 0.80f, 0.88f, 1.15f);

        // 底部宽空格
        add(sb, first, width, height, "KEY_SPACE", 0.48f, 0.90f, 2.4f);

        sb.append("]}");
        return sb.toString();
    }

    private static boolean add(StringBuilder sb, boolean first, int width, int height,
                               String binding, float fx, float fy, float scale) {
        if (!first) sb.append(',');
        int x = Math.round(fx * width);
        int y = Math.round(fy * height);
        sb.append("{\"type\":\"BUTTON\",\"shape\":\"CIRCLE\",\"bindings\":[\"")
          .append(binding).append("\",\"NONE\",\"NONE\",\"NONE\"],\"scale\":").append(scale)
          .append(",\"x\":").append((float) x / width)
          .append(",\"y\":").append((float) y / height)
          .append(",\"toggleSwitch\":false,\"text\":\"\",\"iconId\":0}");
        return false;
    }
}
