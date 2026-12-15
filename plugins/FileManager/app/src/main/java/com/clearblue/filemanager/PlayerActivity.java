package com.clearblue.filemanager;

import android.app.Activity;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.MediaController;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;

import java.io.File;

/** 内置播放器：音频用 MediaPlayer + 进度条，视频用 VideoView，不跳出插件。 */
public class PlayerActivity extends Activity {

    public static final String EXTRA_PATH = "path";

    private Palette p;
    private MediaPlayer player;
    private SeekBar seek;
    private TextView time;
    private TextView playBtn;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private int duration;

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(LocaleHelper.wrap(base));
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        
        SpringStyle.install(this);
String t = LocaleHelper.theme(this);
        boolean dark = "dark".equals(t) || (!"light".equals(t) && Palette.systemDark(this));
        setTheme(dark ? R.style.Theme_FM_Dark : R.style.Theme_FM_Light);
        p = Palette.of(this);
        String path = getIntent() == null ? null : getIntent().getStringExtra(EXTRA_PATH);
        if (path == null) {
            finish();
            return;
        }
        File f = new File(path);
        if (Files.categoryOf(f) == Files.CAT_VIDEO) {
            setContentView(video(f));
        } else {
            setContentView(audio(f));
        }
    }

    private View header(File f) {
        LinearLayout bar = Ui.row(this);
        Ui.pad(bar, this, 12, 12, 14, 8);
        TextView back = Ui.tv(this, getString(R.string.action_back), 13.5f, p.textSub);
        Ui.pad(back, this, 8, 6, 8, 6);
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        bar.addView(back);
        LinearLayout titles = Ui.col(this);
        Ui.pad(titles, this, 8, 0, 0, 0);
        TextView name = Ui.tv(this, f.getName(), 15, p.text, true);
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        titles.addView(name);
        titles.addView(Ui.tv(this, Files.human(f.length()), 11.5f, p.textSub));
        bar.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return bar;
    }

    private View video(File f) {
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(0xFF000000);
        root.addView(header(f), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        VideoView vv = new VideoView(this);
        MediaController mc = new MediaController(this);
        mc.setAnchorView(vv);
        vv.setMediaController(mc);
        vv.setVideoPath(f.getAbsolutePath());
        vv.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
            @Override
            public void onPrepared(MediaPlayer mp) {
                vv.start();
            }
        });
        vv.setOnErrorListener(new MediaPlayer.OnErrorListener() {
            @Override
            public boolean onError(MediaPlayer mp, int what, int extra) {
                Tr.toast(PlayerActivity.this, R.string.player_fail,
                        Toast.LENGTH_SHORT).show();
                return true;
            }
        });
        root.addView(vv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return root;
    }

    private View audio(File f) {
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(p.bg);
        root.addView(header(f), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout body = Ui.col(this);
        body.setGravity(Gravity.CENTER_HORIZONTAL);
        Ui.pad(body, this, 20, 30, 20, 20);

        FrameLayout art = new FrameLayout(this);
        art.setBackground(Ui.bg(this, p.surfaceAlt, 24));
        GlyphView g = new GlyphView(this);
        g.setGlyph(GlyphView.AUDIO);
        g.setTint(p.primary);
        art.addView(g, new FrameLayout.LayoutParams(Ui.dp(this, 56), Ui.dp(this, 56), Gravity.CENTER));
        body.addView(art, new LinearLayout.LayoutParams(Ui.dp(this, 140), Ui.dp(this, 140)));

        time = Ui.tv(this, "00:00 / 00:00", 12, p.textSub);
        Ui.pad(time, this, 0, 18, 0, 6);
        body.addView(time);

        seek = new SeekBar(this);
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                if (fromUser && player != null) player.seekTo(progress);
            }

            @Override
            public void onStartTrackingTouch(SeekBar sb) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar sb) {
            }
        });
        body.addView(seek, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        playBtn = Ui.tv(this, getString(R.string.player_pause), 13, p.onPrimary, true);
        playBtn.setGravity(Gravity.CENTER);
        Ui.pad(playBtn, this, 0, 12, 0, 12);
        playBtn.setBackground(Ui.bg(this, p.primary, 22));
        playBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggle();
            }
        });
        LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(Ui.dp(this, 160),
                ViewGroup.LayoutParams.WRAP_CONTENT);
        pl.topMargin = Ui.dp(this, 18);
        body.addView(playBtn, pl);

        root.addView(body, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        startPlayer(f);
        return root;
    }

    private void startPlayer(File f) {
        try {
            player = new MediaPlayer();
            player.setAudioStreamType(AudioManager.STREAM_MUSIC);
            player.setDataSource(f.getAbsolutePath());
            player.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override
                public void onPrepared(MediaPlayer mp) {
                    duration = mp.getDuration();
                    seek.setMax(Math.max(1, duration));
                    mp.start();
                    tick();
                }
            });
            player.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override
                public void onCompletion(MediaPlayer mp) {
                    if (playBtn != null) playBtn.setText(getString(R.string.player_play));
                }
            });
            player.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override
                public boolean onError(MediaPlayer mp, int what, int extra) {
                    Tr.toast(PlayerActivity.this, R.string.player_fail,
                            Toast.LENGTH_SHORT).show();
                    return true;
                }
            });
            player.prepareAsync();
        } catch (Throwable t) {
            Tr.toast(this, R.string.player_fail, Toast.LENGTH_SHORT).show();
        }
    }

    private void toggle() {
        if (player == null) return;
        try {
            if (player.isPlaying()) {
                player.pause();
                playBtn.setText(getString(R.string.player_play));
            } else {
                player.start();
                playBtn.setText(getString(R.string.player_pause));
                tick();
            }
        } catch (Throwable ignored) {
        }
    }

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            if (player == null) return;
            try {
                int pos = player.getCurrentPosition();
                seek.setProgress(pos);
                time.setText(fmt(pos) + " / " + fmt(duration));
                if (player.isPlaying()) ui.postDelayed(this, 500);
            } catch (Throwable ignored) {
            }
        }
    };

    private void tick() {
        ui.removeCallbacks(ticker);
        ui.post(ticker);
    }

    private String fmt(int ms) {
        int s = Math.max(0, ms) / 1000;
        return String.format("%02d:%02d", s / 60, s % 60);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (player != null && player.isPlaying()) {
            try {
                player.pause();
            } catch (Throwable ignored) {
            }
        }
    }

    @Override
    protected void onDestroy() {
        ui.removeCallbacksAndMessages(null);
        if (player != null) {
            try {
                player.release();
            } catch (Throwable ignored) {
            }
            player = null;
        }
        super.onDestroy();
    }
}
