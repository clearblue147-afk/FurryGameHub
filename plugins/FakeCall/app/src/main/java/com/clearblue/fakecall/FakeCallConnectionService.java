package com.clearblue.fakecall;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.telecom.Connection;
import android.telecom.ConnectionRequest;
import android.telecom.ConnectionService;
import android.telecom.DisconnectCause;
import android.telecom.PhoneAccountHandle;
import android.telecom.TelecomManager;

/**
 * Telecom 自管来电服务。系统电话界面来接听/挂断，插件只负责提供号码、名称和模拟声音。
 * 这是 VoIP 自管连接，不是运营商真实来电；号码未存通讯录时系统不会自己补名称/图标。
 */
public class FakeCallConnectionService extends ConnectionService {

    private static final String CHANNEL = "fakecall";
    private static final int NOTIFY_ID = 7711;
    private static final String ACTION_HANGUP = "com.clearblue.fakecall.HANGUP";
    private CallAudio audio;
    private static FakeCallConnectionService live;
    private Connection current;
    private long answeredAt;
    private boolean answered, logged;

    @Override public void onCreate() {
        super.onCreate();
        live = this;
    }

    /** 由插件来电界面调用：走 Telecom 的 Connection.onAnswer。 */
    static void answerCurrent() {
        FakeCallConnectionService s = live;
        if (s != null && s.current != null) s.answer();
    }

    /** 由插件来电界面调用：走 Telecom 的 disconnect/reject，系统通话状态才会结束。 */
    static void hangupCurrent() {
        FakeCallConnectionService s = live;
        if (s != null && s.current != null) s.finish(!s.answered);
    }

    @Override public Connection onCreateIncomingConnection(PhoneAccountHandle account,
                                                           ConnectionRequest request) {
        audio = new CallAudio(this);
        audio.startIncoming();
        final String number = CallSession.number;
        final String name = CallSession.name;
        Connection c = new Connection() {
            @Override public void onAnswer() { answer(); }
            @Override public void onAnswer(int videoState) { answer(); }
            @Override public void onShowIncomingCallUi() {
                try { startActivity(incomingUiIntent()); } catch (Throwable ignored) {}
            }
            @Override public void onReject() { finish(true); }
            @Override public void onReject(int rejectCode) { finish(true); }
            @Override public void onReject(String replyMessage) { finish(true); }
            @Override public void onDisconnect() { finish(!answered); }
            @Override public void onAbort() { finish(true); }
            @Override public void onHold() { setOnHold(); }
            @Override public void onUnhold() { setActive(); }
            @Override public void onMuteStateChanged(boolean isMuted) {
                if (audio != null) audio.mute(isMuted);
            }
        };
        c.setConnectionProperties(Connection.PROPERTY_SELF_MANAGED);
        c.setAddress(Uri.fromParts("tel", number, null), TelecomManager.PRESENTATION_ALLOWED);
        // 名称优先级：用户填写的名称 > 官方机构号码表 > 交给系统识别。
        // 官方号码表只给名称，不塞图标；图标由系统电话的号码识别库决定。
        // 普通个人号码不在表内，名称留空，系统只显示号码。
        String display = name == null ? "" : name.trim();
        if (display.length() == 0) display = OfficialCaller.name(this, number);
        if (display.length() > 0) {
            c.setCallerDisplayName(display, TelecomManager.PRESENTATION_ALLOWED);
        }
        // 不主动标记为 VoIP，尽量让系统按普通来电处理；音频仍由本机播放。
        c.setInitializing();
        c.setInitialized();
        current = c;
        notifyCall("模拟来电", number + "  ·  点击下方“结束”可挂断");
        return c;
    }

    private void answer() {
        if (answered) return;
        answered = true;
        answeredAt = System.currentTimeMillis();
        if (audio != null) {
            audio.stopIncoming();
            audio.startVoice();
        }
        if (current != null) current.setActive();
        notifyCall("模拟通话中", CallSession.number + "  ·  点击“结束”挂断");
    }

    private void finish(boolean missed) {
        if (logged) return;
        logged = true;
        if (audio != null) audio.stopAll();
        cancelNotify();
        int seconds = answered ? (int) ((System.currentTimeMillis() - answeredAt) / 1000) : 0;
        CallLog.add(this, CallSession.number, CallSession.name, seconds, missed);
        if (CallSession.logToSystem) {
            SystemLog.add(this, CallSession.number, CallSession.name, seconds, missed);
        }
        try {
            if (current != null) {
                current.setDisconnected(new DisconnectCause(missed ? DisconnectCause.REJECTED : DisconnectCause.LOCAL));
                current.destroy();
            }
        } catch (Throwable ignored) {}
    }

    private Intent incomingUiIntent() {
        Intent ui = new Intent(this, FakeCallActivity.class);
        ui.putExtra("number", CallSession.number);
        ui.putExtra("name", CallSession.displayName(this));
        ui.putExtra("ring", false);
        ui.putExtra("vibrate", false);
        ui.putExtra("voice", CallSession.voice);
        ui.putExtra("auto", false);
        ui.putExtra("script", CallSession.script);
        ui.putExtra("system_call", true);
        ui.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return ui;
    }

    @Override public void onCreateIncomingConnectionFailed(PhoneAccountHandle account,
                                                           ConnectionRequest request) {
        if (audio != null) audio.stopAll();
        cancelNotify();
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_HANGUP.equals(intent.getAction())) {
            finish(true);
            return START_NOT_STICKY;
        }
        return super.onStartCommand(intent, flags, startId);
    }

    @Override public void onDestroy() {
        if (live == this) live = null;
        if (audio != null) audio.stopAll();
        cancelNotify();
        super.onDestroy();
    }

    /** 系统通话界面之外的兜底挂断入口；通知栏可结束模拟来电，避免卡住。 */
    private void notifyCall(String title, String text) {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm == null) return;
            if (Build.VERSION.SDK_INT >= 26) {
                NotificationChannel ch = new NotificationChannel(CHANNEL, "模拟来电",
                        NotificationManager.IMPORTANCE_HIGH);
                ch.setDescription("假来电的系统来电路线");
                nm.createNotificationChannel(ch);
            }
            Intent hang = new Intent(this, FakeCallConnectionService.class).setAction(ACTION_HANGUP);
            PendingIntent pi = PendingIntent.getService(this, 1, hang,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            Notification.Builder b = Build.VERSION.SDK_INT >= 26
                    ? new Notification.Builder(this, CHANNEL) : new Notification.Builder(this);
            b.setSmallIcon(R.drawable.ic_fakecall_small)
                    .setContentTitle(title)
                    .setContentText(text)
                    .setOngoing(true)
                    .setCategory(Notification.CATEGORY_CALL)
                    .setFullScreenIntent(PendingIntent.getActivity(this, 2,
                            incomingUiIntent(),
                            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE), true)
                    .addAction(new Notification.Action.Builder(null, "结束模拟来电", pi).build());
            nm.notify(NOTIFY_ID, b.build());
        } catch (Throwable ignored) {
        }
    }

    private void cancelNotify() {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null) nm.cancel(NOTIFY_ID);
        } catch (Throwable ignored) {
        }
    }
}
