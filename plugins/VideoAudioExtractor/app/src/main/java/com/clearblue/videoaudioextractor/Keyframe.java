package com.clearblue.videoaudioextractor;

/** 一个关键帧：时间位置、音量增益，以及到下一个关键帧之间使用的曲线。 */
public final class Keyframe {

    public final int timeMs;
    public final float gain;
    public final Curve curve;

    public Keyframe(int timeMs, float gain, Curve curve) {
        this.timeMs = Math.max(0, timeMs);
        this.gain = Math.max(0f, gain);
        this.curve = curve == null ? Curve.of(Curve.LINEAR) : curve;
    }

    @Override
    public String toString() {
        return timeMs + "|" + gain + "|" + curve.id();
    }

    public static Keyframe parse(String s) {
        try {
            String[] p = s.split("\\|");
            return new Keyframe(Integer.parseInt(p[0]), Float.parseFloat(p[1]), Curve.fromId(p[2]));
        } catch (Throwable t) {
            return new Keyframe(0, 1f, Curve.of(Curve.LINEAR));
        }
    }
}
