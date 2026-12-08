package com.clearblue.videoaudioextractor;

import java.io.File;

/**
 * 本机 MP3 编码：用纯 Java 的 LAME 移植（jump3r）把 WAV 直接压成 MP3。
 *
 * 以前 MP3 只能靠云端转码，没配转码地址就等于"导出不了"；
 * 现在先在本机编码，成功就落盘，只有本机失败时才退回云端（如果用户配了地址）。
 */
public final class Mp3Encoder {

    private Mp3Encoder() {
    }

    /**
     * 把 wav 编成 mp3。成功返回 true；任何异常都当成失败，不往外抛。
     *
     * @param bitrateKbps 目标码率（128 / 320），取值范围由 LAME 决定
     */
    public static boolean encode(File wav, int bitrateKbps, File out) {
        if (wav == null || !wav.isFile() || out == null) return false;
        File parent = out.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) return false;
        try {
            if (out.exists() && !out.delete()) return false;
            int br = bitrateKbps <= 0 ? 128 : bitrateKbps;
            String[] args = {
                    "--quiet",
                    "-b", Integer.toString(br),
                    "-m", "s",
                    wav.getAbsolutePath(),
                    out.getAbsolutePath()};
            int rc = new de.sciss.jump3r.Main().run(args);
            return rc == 0 && out.isFile() && out.length() > 0;
        } catch (Throwable t) {
            return false;
        }
    }
}
