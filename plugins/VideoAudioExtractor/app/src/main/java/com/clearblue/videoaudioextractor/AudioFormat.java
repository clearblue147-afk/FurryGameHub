package com.clearblue.videoaudioextractor;

import java.util.ArrayList;
import java.util.List;

/**
 * 可导出的音频格式目录。
 *
 * 分三类：WAV 自己直接写（3 种位深 × 5 种采样率 × 单双声道，共 30 种组合）；
 * M4A(AAC) 与 FLAC 交给设备自带的编码器（不是每台设备都有，没有时会明确说明）；
 * MP3 用内置的纯 Java 编码器在本机直接压，离线也能导；编不出来时才退回云端转码。
 */
public final class AudioFormat {

    public static final int PCM16 = 1;
    public static final int PCM24 = 2;
    public static final int PCM32F = 3;

    /** 写出方式：本机直接写 WAV。 */
    public static final int VIA_WAV = 0;
    /** 写出方式：交给设备自带编码器。 */
    public static final int VIA_DEVICE = 1;
    /** 写出方式：需要联网转码。 */
    public static final int VIA_CLOUD = 2;

    public final String id;
    public final String label;
    public final String ext;
    /** WAV 的位深 / 编码类型，其它格式为 0。 */
    public final int encoding;
    public final int sampleRate;
    public final int channels;
    /** 写出方式：见 VIA_* 常量。 */
    public final int kind;

    private AudioFormat(String id, String label, String ext, int encoding, int sampleRate,
                        int channels, int kind) {
        this.id = id;
        this.label = label;
        this.ext = ext;
        this.encoding = encoding;
        this.sampleRate = sampleRate;
        this.channels = channels;
        this.kind = kind;
    }

    public String shortId() {
        if (kind != VIA_WAV) return id;
        String bits = encoding == PCM16 ? "16bit" : encoding == PCM24 ? "24bit" : "32float";
        return "wav_" + bits + "_" + sampleRate + (channels == 1 ? "_mono" : "_stereo");
    }

    /** 需要联网才能写出的格式。 */
    public boolean needsNetwork() {
        return kind == VIA_CLOUD;
    }

    /** WAV 的 30 种组合。 */
    public static List<AudioFormat> catalog() {
        int[] rates = {44100, 48000, 22050, 16000, 8000};
        List<AudioFormat> list = new ArrayList<AudioFormat>();
        for (int rate : rates) {
            for (int ch = 1; ch <= 2; ch++) {
                String chName = ch == 1 ? "单声道" : "立体声";
                list.add(new AudioFormat("wav16_" + rate + "_" + ch,
                        "WAV · 16 位 · " + rate + " Hz · " + chName,
                        "wav", PCM16, rate, ch, VIA_WAV));
                list.add(new AudioFormat("wav24_" + rate + "_" + ch,
                        "WAV · 24 位 · " + rate + " Hz · " + chName,
                        "wav", PCM24, rate, ch, VIA_WAV));
                list.add(new AudioFormat("wav32f_" + rate + "_" + ch,
                        "WAV · 32 位浮点 · " + rate + " Hz · " + chName,
                        "wav", PCM32F, rate, ch, VIA_WAV));
            }
        }
        return list;
    }

    /** 除 WAV 之外追加的格式：M4A / FLAC 走本机编码器，MP3 需要联网转码。 */
    public static List<AudioFormat> extras() {
        List<AudioFormat> list = new ArrayList<AudioFormat>();
        list.add(new AudioFormat("mp3_320_44100_2", "MP3 · 320 kbps · 44100 Hz · 立体声",
                "mp3", 0, 44100, 2, VIA_CLOUD));
        list.add(new AudioFormat("mp3_128_44100_2", "MP3 · 128 kbps · 44100 Hz · 立体声",
                "mp3", 0, 44100, 2, VIA_CLOUD));
        list.add(new AudioFormat("m4a_aac_44100_2", "M4A(AAC) · 192 kbps · 44100 Hz · 立体声",
                "m4a", 0, 44100, 2, VIA_DEVICE));
        list.add(new AudioFormat("flac_16_44100_2", "FLAC · 16 位 · 44100 Hz · 立体声",
                "flac", 0, 44100, 2, VIA_DEVICE));
        return list;
    }

    /** 全部可选格式：30 种 WAV + 追加格式。 */
    public static List<AudioFormat> all() {
        List<AudioFormat> list = new ArrayList<AudioFormat>(catalog());
        list.addAll(extras());
        return list;
    }

    public static AudioFormat byId(String id) {
        for (AudioFormat f : all()) {
            if (f.id.equals(id)) return f;
        }
        return null;
    }
}