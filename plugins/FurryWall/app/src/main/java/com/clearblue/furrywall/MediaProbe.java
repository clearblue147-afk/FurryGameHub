package com.clearblue.furrywall;

import android.media.MediaMetadataRetriever;
import android.os.Build;

/** 视频元数据：只为把“真实档位”补全，不猜测。 */
public final class MediaProbe {
    private MediaProbe() {}

    public static void fill(WallpaperItem item) {
        if (item == null || !item.isVideo()) return;
        MediaMetadataRetriever r = new MediaMetadataRetriever();
        try {
            if (item.isLocal()) r.setDataSource(item.localPath);
            else {
                java.util.HashMap<String, String> h = new java.util.HashMap<String, String>();
                h.put("User-Agent", "Clearwild/1.0");
                r.setDataSource(item.fullUrl, h);
            }
            String w = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH);
            String h = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT);
            if (w != null) item.width = Integer.parseInt(w);
            if (h != null) item.height = Integer.parseInt(h);
            if (Build.VERSION.SDK_INT >= 23) {
                String fps = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE);
                if (fps != null) item.fps = Float.parseFloat(fps);
            }
            if (item.fps <= 0) {
                String count = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT);
                String dur = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
                if (count != null && dur != null) {
                    float d = Float.parseFloat(dur) / 1000f;
                    if (d > 0) item.fps = Float.parseFloat(count) / d;
                }
            }
            if (item.width > 0 && item.height > 0 && item.tags.contains("portrait") == false
                    && item.tags.contains("landscape") == false) {
                item.tags.add(item.height >= item.width ? "portrait" : "landscape");
            }
        } catch (Throwable ignored) {
        } finally {
            try { r.release(); } catch (Throwable ignored) {}
        }
    }
}
