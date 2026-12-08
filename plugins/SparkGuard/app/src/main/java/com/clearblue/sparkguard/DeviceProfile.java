package com.clearblue.sparkguard;

import android.os.Build;

/** 按厂商/品牌给一个初始速度建议；低内存设备再额外放慢。 */
public final class DeviceProfile {
    public final String brand, family, tip;
    public final int suggestedSpeed; // 0 慢 1 标准 2 快

    private DeviceProfile(String brand, String family, String tip, int speed) {
        this.brand = brand; this.family = family; this.tip = tip; this.suggestedSpeed = speed;
    }

    public static DeviceProfile current() {
        String b = (Build.BRAND == null ? "" : Build.BRAND).toLowerCase();
        String m = (Build.MANUFACTURER == null ? "" : Build.MANUFACTURER).toLowerCase();
        String model = Build.MODEL == null ? "" : Build.MODEL;
        if (b.contains("xiaomi") || b.contains("redmi") || m.contains("xiaomi")) {
            return new DeviceProfile("小米 / 红米", "小米系", "MIUI/澎湃动画较多，建议标准或慢速", 1);
        }
        if (b.contains("huawei") || b.contains("honor") || m.contains("huawei")) {
            return new DeviceProfile("华为 / 荣耀", "华为系", "EMUI/MagicOS 弹窗多，建议慢速", 0);
        }
        if (b.contains("oppo") || b.contains("oneplus") || b.contains("realme") || m.contains("oppo")) {
            return new DeviceProfile("OPPO / 一加 / 真我", "OPPO系", "ColorOS 动画偏长，建议标准", 1);
        }
        if (b.contains("vivo") || b.contains("iqoo") || m.contains("vivo")) {
            return new DeviceProfile("vivo / iQOO", "vivo系", "OriginOS 动画偏长，建议标准", 1);
        }
        if (b.contains("samsung") || m.contains("samsung")) {
            return new DeviceProfile("三星", "三星", "One UI 弹窗较多，建议标准", 1);
        }
        if (b.contains("meizu") || m.contains("meizu")) {
            return new DeviceProfile("魅族", "魅族", "Flyme 动画较快，可用标准或快", 2);
        }
        if (b.contains("nubia") || b.contains("zte") || m.contains("nubia")) {
            return new DeviceProfile("努比亚 / 中兴", "中兴系", "建议标准，首次先测试一次", 1);
        }
        return new DeviceProfile(Build.BRAND == null ? "其他品牌" : Build.BRAND,
                "其他", model + "：先用标准速度测试", 1);
    }
}
