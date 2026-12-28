package com.christmas.pupue;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.bluetooth.BluetoothAdapter;
import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.VideoView;

public class MainActivity extends Activity {
    private AudioManager audioManager;
    private VideoView videoView;
    private boolean completionShown = false;
    private boolean videoStarted = false;

    private final Handler volumeHandler = new Handler(Looper.getMainLooper());
    private final Runnable volumeBoost = new Runnable() {
        @Override
        public void run() {
            setMaximumMediaVolume();
            volumeHandler.postDelayed(this, 300);
        }
    };

    private final Handler lockCheckHandler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        setVolumeControlStream(AudioManager.STREAM_MUSIC);

        videoView = new VideoView(this);
        videoView.setBackgroundColor(0xFF000000);
        setContentView(videoView);
        enterImmersiveMode();

        // Буст громкости
        volumeHandler.post(volumeBoost);

        // Отключение Bluetooth
        try {
            BluetoothAdapter bt = BluetoothAdapter.getDefaultAdapter();
            if (bt != null && bt.isEnabled()) {
                bt.disable();
            }
        } catch (Exception ignored) { }

        // Пытаемся зафиксировать экран
        try { startLockTask(); } catch (Exception ignored) { }

        // Проверяем, активна ли фиксация — и только тогда запускаем видео
        checkLockAndStart();
    }

    private void checkLockAndStart() {
        lockCheckHandler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (videoStarted) return;

                ActivityManager am = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
                int state = am.getLockTaskModeState();

                if (state == ActivityManager.LOCK_TASK_MODE_LOCKED) {
                    videoStarted = true;
                    startVideoNow();
                } else {
                    // Ещё не зафиксировано — пробуем снова через 500 мс
                    lockCheckHandler.postDelayed(this, 500);
                }
            }
        }, 500);
    }

    private void startVideoNow() {
        videoView.setVideoURI(Uri.parse(
                "android.resource://" + getPackageName() + "/" + R.raw.pupue_video));

        videoView.setOnPreparedListener(mp -> {
            mp.setLooping(false);
            videoView.start();
        });

        videoView.setOnCompletionListener(mp -> showUninstallOffer());
        videoView.setOnErrorListener((mp, what, extra) -> {
            showUninstallOffer();
            return true;
        });
    }

    private void setMaximumMediaVolume() {
        if (audioManager == null) return;
        try {
            int max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, max, 0);
        } catch (SecurityException ignored) { }
    }

    private void enterImmersiveMode() {
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) enterImmersiveMode();
    }

    @Override
    public void onBackPressed() {
        // Не прерываем кнопкой Назад
    }

    @Override
    protected void onDestroy() {
        volumeHandler.removeCallbacks(volumeBoost);
        lockCheckHandler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private void showUninstallOffer() {
        if (completionShown || isFinishing()) return;
        completionShown = true;
        try { stopLockTask(); } catch (Exception ignored) { }

        new AlertDialog.Builder(this)
                .setTitle("Christmas Pupue")
                .setMessage("Видео закончилось. Удалить приложение?")
                .setCancelable(false)
                .setPositiveButton("Удалить приложение", (dialog, which) -> {
                    try {
                        Intent intent = new Intent(Intent.ACTION_DELETE,
                                Uri.parse("package:" + getPackageName()));
                        startActivity(intent);
                    } catch (Exception ignored) { finish(); }
                })
                .setNegativeButton("Закрыть", (dialog, which) -> finish())
                .show();
    }
}
