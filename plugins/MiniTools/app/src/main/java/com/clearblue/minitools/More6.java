package com.clearblue.minitools;

import java.util.Locale;

/** 音乐、服装尺码、屏幕与摄影，共 104 个独立工具。 */
final class More6 {

    private More6() {}

    private static Tool.In in(String zh, String tw, String en) {
        return new Tool.In(zh, tw, en, "输入数字", "輸入數字", "A number", false);
    }

    static void addAll() {
        music();
        clothing();
        screen();
        photo();
    }

    // ================= 音乐 =================
    private static final String[] NOTE_ZH = {"C", "C♯/D♭", "D", "D♯/E♭", "E", "F", "F♯/G♭", "G", "G♯/A♭", "A", "A♯/B♭", "B"};
    private static final String[] NOTE_SOLFA = {"do", "do♯", "re", "re♯", "mi", "fa", "fa♯", "sol", "sol♯", "la", "la♯", "si"};

    private static void music() {
        // 12 个音：查任意八度的频率与 MIDI 号
        for (int i = 0; i < 12; i++) {
            final int idx = i;
            final String name = NOTE_ZH[i];
            Tools.add(Tools.t("m.note." + i, "music", name + " 音频率", name + " 音頻率", name + " frequency",
                    "第 " + (i + 1) + " 个半音：" + NOTE_SOLFA[i] + "，输入八度（-1 到 9）得到频率与 MIDI 号。",
                    "第 " + (i + 1) + " 個半音：" + NOTE_SOLFA[i] + "，輸入八度（-1 到 9）得到頻率與 MIDI 號。",
                    "Semitone " + (i + 1) + ": enter an octave (-1 to 9) for frequency and MIDI number.",
                    new Tool.In[]{in("八度", "八度", "Octave")}, (c, inp) -> {
                        int oct = (int) Gen.n(inp, 0);
                        if (oct < -1 || oct > 9) throw new IllegalArgumentException("octave");
                        int midi = (oct + 1) * 12 + idx;
                        double hz = 440.0 * Math.pow(2, (midi - 69) / 12.0);
                        return name + oct + "\n" + L.t(c, "频率 ", "頻率 ", "Frequency ") + Gen.f(hz, 2) + " Hz"
                                + "\nMIDI " + midi + "\n" + L.t(c, "波长 ", "波長 ", "Wavelength ")
                                + Gen.f(343.0 / hz * 100, 1) + " cm";
                    }));
        }

        // 24 个音程：半音数 → 名称、频率比、两个音之间的距离
        String[][] iv = {
                {"0", "纯一度", "純一度", "Unison"}, {"1", "小二度", "小二度", "Minor 2nd"},
                {"2", "大二度", "大二度", "Major 2nd"}, {"3", "小三度", "小三度", "Minor 3rd"},
                {"4", "大三度", "大三度", "Major 3rd"}, {"5", "纯四度", "純四度", "Perfect 4th"},
                {"6", "三全音", "三全音", "Tritone"}, {"7", "纯五度", "純五度", "Perfect 5th"},
                {"8", "小六度", "小六度", "Minor 6th"}, {"9", "大六度", "大六度", "Major 6th"},
                {"10", "小七度", "小七度", "Minor 7th"}, {"11", "大七度", "大七度", "Major 7th"},
                {"12", "纯八度", "純八度", "Octave"},
        };
        for (String[] row : iv) {
            final int semi = Integer.parseInt(row[0]);
            Tools.add(Tools.t("m.iv." + semi, "music", row[1] + " 音程", row[1] + " 音程", row[3] + " interval",
                    "给一个起始频率，算出升高 " + semi + " 个半音后的频率。",
                    "給一個起始頻率，算出升高 " + semi + " 個半音後的頻率。",
                    "Raise a frequency by " + semi + " semitones.",
                    new Tool.In[]{in("起始频率 Hz", "起始頻率 Hz", "Start Hz")}, (c, inp) -> {
                        double f = Gen.n(inp, 0);
                        if (f <= 0) throw new IllegalArgumentException("hz");
                        double up = f * Math.pow(2, semi / 12.0);
                        return L.t(c, "上行 ", "上行 ", "Up ") + Gen.f(up, 2) + " Hz"
                                + "\n" + L.t(c, "下行 ", "下行 ", "Down ") + Gen.f(f / Math.pow(2, semi / 12.0), 2) + " Hz"
                                + "\n" + L.t(c, "频率比 ", "頻率比 ", "Ratio ") + Gen.f(up / f, 4);
                    }));
        }
        // 12 个大三和弦根音
        for (int i = 0; i < 12; i++) {
            final int root = i;
            Tools.add(Tools.t("m.chord." + i, "music", NOTE_ZH[i] + " 大三和弦", NOTE_ZH[i] + " 大三和弦",
                    NOTE_ZH[i] + " major chord",
                    "以 " + NOTE_ZH[i] + " 为根音的大三和弦，给出三个音与频率比。",
                    "以 " + NOTE_ZH[i] + " 為根音的大三和弦，給出三個音與頻率比。",
                    "Major triad on " + NOTE_ZH[i] + ": the three notes and their ratios.",
                    new Tool.In[]{in("根音频率 Hz", "根音頻率 Hz", "Root Hz")}, (c, inp) -> {
                        double f = Gen.n(inp, 0);
                        if (f <= 0) throw new IllegalArgumentException("hz");
                        String n1 = NOTE_ZH[root], n2 = NOTE_ZH[(root + 4) % 12], n3 = NOTE_ZH[(root + 7) % 12];
                        return n1 + " · " + n2 + " · " + n3
                                + "\n" + Gen.f(f, 2) + " / " + Gen.f(f * Math.pow(2, 4 / 12.0), 2)
                                + " / " + Gen.f(f * Math.pow(2, 7 / 12.0), 2) + " Hz"
                                + "\n" + L.t(c, "频率比 4:5:6", "頻率比 4:5:6", "Ratios 4:5:6");
                    }));
        }
        // 12 个调的拍速换算：BPM → 每拍毫秒 / 一小节时长（4/4）
        for (int bpm = 60; bpm <= 180; bpm += 10) {
            final int b = bpm;
            Tools.add(Tools.t("m.bpm." + b, "music", b + " BPM 时间", b + " BPM 時間", b + " BPM timing",
                    "这个速度下每拍多少毫秒、4/4 一小节多长、16 分音符多长。",
                    "這個速度下每拍多少毫秒、4/4 一小節多長、16 分音符多長。",
                    "Beat length, bar length and 16th-note length at this tempo.",
                    new Tool.In[]{}, (c, inp) -> {
                        double beat = 60000.0 / b;
                        return L.t(c, "每拍 ", "每拍 ", "Per beat ") + Gen.f(beat, 1) + " ms"
                                + "\n" + L.t(c, "4/4 一小节 ", "4/4 一小節 ", "4/4 bar ") + Gen.f(beat * 4, 1) + " ms"
                                + "\n" + L.t(c, "16 分音符 ", "16 分音符 ", "16th note ") + Gen.f(beat / 4, 1) + " ms"
                                + "\n" + L.t(c, "一分钟拍数 ", "一分鐘拍數 ", "Beats per minute ") + b;
                    }));
        }
    }

    // ================= 服装尺码 =================
    private static void clothing() {
        // 鞋码：欧码 → 中国码 / 美码 / 英码 / 脚长
        for (int eu = 35; eu <= 46; eu++) {
            final int e = eu;
            Tools.add(Tools.t("c2.shoe." + eu, "life", "欧码 " + eu + " 鞋码", "歐碼 " + eu + " 鞋碼", "EU " + eu + " shoe",
                    "欧码换中国码、美码、英码和脚长（厘米）。", "歐碼換中國碼、美碼、英碼和腳長（公分）。",
                    "EU size to CN, US, UK and foot length.",
                    new Tool.In[]{}, (c, inp) -> {
                        double us = e - 33;
                        double uk = e - 34;
                        double cm = 0.5 * e + 5.5;
                        return L.t(c, "中国码 ", "中國碼 ", "CN ") + e
                                + "\nUS " + Gen.f(Math.max(3, us - 0.5), 1) + " / " + Gen.f(us, 1)
                                + "\nUK " + Gen.f(Math.max(2, uk - 0.5), 1) + " / " + Gen.f(uk, 1)
                                + "\n" + L.t(c, "脚长 ", "腳長 ", "Foot ") + Gen.f(cm, 1) + " cm";
                    }));
        }
        // 12 组男女上装尺码
        String[][] cloth = {
                {"XS", "160/80A", "155/76A"}, {"S", "165/84A", "160/80A"},
                {"M", "170/88A", "165/84A"}, {"L", "175/92A", "170/88A"},
                {"XL", "180/96A", "175/92A"}, {"XXL", "185/100A", "180/96A"},
        };
        for (String[] row : cloth) {
            Tools.add(Tools.t("c2.top." + row[0], "life", row[0] + " 上装尺码", row[0] + " 上衣尺碼",
                    row[0] + " top size",
                    "这个尺码对应的身高/胸围（男 / 女）、欧码和美码。",
                    "這個尺碼對應的身高/胸圍（男 / 女）、歐碼和美碼。",
                    "Height and chest for this size (men / women), plus EU and US labels.",
                    new Tool.In[]{}, (c, inp) -> L.t(c, "男装 ", "男裝 ", "Men ") + row[1]
                            + "\n" + L.t(c, "女装 ", "女裝 ", "Women ") + row[2]
                            + "\nEU " + (row[0].length() + 34) + " / US " + row[0]));
        }
    }

    // ================= 屏幕 =================
    private static void screen() {
        // 常见分辨率 × 两种对角线：PPI 与点距
        String[][] res = {
                {"1280x720", "1280", "720"}, {"1920x1080", "1920", "1080"},
                {"2560x1440", "2560", "1440"}, {"3840x2160", "3840", "2160"},
                {"2560x1600", "2560", "1600"}, {"2880x1800", "2880", "1800"},
                {"1080x2400", "1080", "2400"}, {"1440x3200", "1440", "3200"},
        };
        for (String[] r : res) {
            final double w = Double.parseDouble(r[1]), h = Double.parseDouble(r[2]);
            Tools.add(Tools.t("sc.ppi." + r[0], "dev", r[0] + " PPI", r[0] + " PPI", r[0] + " PPI",
                    "输入屏幕对角线英寸数，算出像素密度与点距。", "輸入螢幕對角線英吋數，算出像素密度與點距。",
                    "Enter the diagonal in inches to get pixel density and dot pitch.",
                    new Tool.In[]{in("对角线 英寸", "對角線 英吋", "Diagonal inch")}, (c, inp) -> {
                        double diag = Gen.n(inp, 0);
                        if (diag <= 0 || diag > 200) throw new IllegalArgumentException("inch");
                        double ppi = Math.sqrt(w * w + h * h) / diag;
                        return Gen.f(ppi, 1) + " PPI\n" + L.t(c, "点距 ", "點距 ", "Dot pitch ")
                                + Gen.f(25.4 / ppi, 4) + " mm\n" + L.t(c, "缩放 2 倍时 ", "縮放 2 倍時 ", "At 2x ")
                                + Gen.f(ppi / 2, 1) + " PPI";
                    }));
        }
        // 宽高比换算：16:9 -> 各尺寸
        String[][] ratio = {
                {"16:9", "16", "9"}, {"4:3", "4", "3"}, {"21:9", "21", "9"},
                {"3:2", "3", "2"}, {"1:1", "1", "1"}, {"9:16", "9", "16"},
                {"2.35:1", "235", "100"},
        };
        for (String[] r : ratio) {
            final double rw = Double.parseDouble(r[1]), rh = Double.parseDouble(r[2]);
            Tools.add(Tools.t("sc.ratio." + r[0].replace(":", "-"), "dev", r[0] + " 宽高换算", r[0] + " 寬高換算",
                    r[0] + " aspect",
                    "给定宽或高，算出另一边；再按某条边求对角线。",
                    "給定寬或高，算出另一邊；再按某條邊求對角線。",
                    "Give one side to get the other, plus the diagonal.",
                    new Tool.In[]{in("已知边长", "已知邊長", "Known side")}, (c, inp) -> {
                        double v = Gen.n(inp, 0);
                        if (v <= 0) throw new IllegalArgumentException("side");
                        return L.t(c, "宽 ", "寬 ", "Width ") + Gen.f(v, 2)
                                + "\n" + L.t(c, "高 ", "高 ", "Height ") + Gen.f(v * rh / rw, 2)
                                + "\n" + L.t(c, "对角线 ", "對角線 ", "Diagonal ")
                                + Gen.f(Math.sqrt(v * v + Math.pow(v * rh / rw, 2)), 2);
                    }));
        }
        // 屏幕尺寸对角线 -> 宽高厘米
        int[] inches = {10, 11, 13, 14, 15, 16, 24, 27, 32, 34, 43, 55, 65, 75};
        for (int inch : inches) {
            final int d = inch;
            Tools.add(Tools.t("sc.size." + inch, "dev", d + " 寸屏尺寸", d + " 吋螢幕尺寸", d + "\" screen size",
                    "16:9 下这台屏幕的宽、高各多少厘米。", "16:9 下這台螢幕的寬、高各多少公分。",
                    "Width and height in centimetres for a 16:9 panel of this diagonal.",
                    new Tool.In[]{}, (c, inp) -> {
                        double diagCm = d * 2.54;
                        double wCm = diagCm * 16 / Math.sqrt(16 * 16 + 9 * 9);
                        double hCm = wCm * 9 / 16;
                        return d + "\" " + L.t(c, "（16:9）", "（16:9）", "(16:9)") + "\n"
                                + L.t(c, "宽 ", "寬 ", "Width ") + Gen.f(wCm, 1) + " cm"
                                + "\n" + L.t(c, "高 ", "高 ", "Height ") + Gen.f(hCm, 1) + " cm"
                                + "\n" + L.t(c, "对角线 ", "對角線 ", "Diagonal ") + Gen.f(diagCm, 1) + " cm";
                    }));
        }
    }

    // ================= 摄影 =================
    private static void photo() {
        int[] fstops = {14, 20, 28, 40, 56, 80, 110, 160};
        int[] evsteps = {1, 2, 3};
        for (int f : fstops) {
            for (int s : evsteps) {
                final double fnum = f / 10.0;
                final int step = s;
                Tools.add(Tools.t("ph.nd." + f + "_" + s, "dev", "f/" + Gen.f(fnum, 1) + " 加 " + step + " 档 ND",
                        "f/" + Gen.f(fnum, 1) + " 加 " + step + " 檔 ND",
                        "ND" + step + " at f/" + Gen.f(fnum, 1),
                        "加 " + step + " 档减光后，等效光圈和进光量变化。", "加 " + step + " 檔減光後，等效光圈和進光量變化。",
                        "Shooting through an ND filter of " + step + " stops: equivalent aperture and light loss.",
                        new Tool.In[]{}, (c, inp) -> {
                            double eq = fnum * Math.pow(2, step / 2.0);
                            return L.t(c, "实际光圈 ", "實際光圈 ", "Aperture ") + "f/" + Gen.f(fnum, 1)
                                    + "\n" + L.t(c, "等效光圈 ", "等效光圈 ", "Equivalent ") + "f/" + Gen.f(eq, 1)
                                    + "\n" + L.t(c, "进光量 ", "進光量 ", "Light ") + Gen.f(100.0 / Math.pow(2, step), 2) + "%"
                                    + "\n" + L.t(c, "快门可延长 ", "快門可延長 ", "Shutter x") + (long) Math.pow(2, step);
                        }));
            }
        }
        // 焦距等效换算
        int[][] crop = {{1, 1}, {3, 2}, {16, 10}, {2, 1}};
        String[] cropName = {"全画幅", "APS-C 1.5x", "M4/3 2x", "1 英寸 2.7x"};
        for (int i = 0; i < crop.length; i++) {
            final double factor = (double) crop[i][0] / crop[i][1];
            Tools.add(Tools.t("ph.crop." + i, "dev", cropName[i] + " 等效焦距", cropName[i] + " 等效焦距",
                    cropName[i] + " equivalent focal length",
                    "这个画幅上装某支镜头，等效全画幅多少毫米。",
                    "這個片幅上裝某支鏡頭，等效全片幅多少毫米。",
                    "Crop factor " + Gen.f(factor, 2) + ": equivalent full-frame focal length.",
                    new Tool.In[]{in("实际焦距 mm", "實際焦距 mm", "Focal mm")}, (c, inp) -> {
                        double f = Gen.n(inp, 0);
                        if (f <= 0) throw new IllegalArgumentException("mm");
                        return Gen.f(f, 1) + " mm → " + Gen.f(f * factor, 1) + " mm"
                                + "\n" + L.t(c, "等效光圈 ", "等效光圈 ", "Equivalent f/")
                                + "f/" + Gen.f(factor, 2) + "x";
                    }));
        }
    }
}
