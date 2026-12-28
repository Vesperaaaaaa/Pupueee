package com.christmas.pupue;

import android.app.Activity;
import android.app.AlertDialog;
import android.bluetooth.BluetoothAdapter;
import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ProgressBar;
import android.widget.VideoView;

public class MainActivity extends Activity {
    private AudioManager audioManager;
    private VideoView videoView;
    private ProgressBar progressBar;
    private FrameLayout rootLayout;
    private boolean completionShown = false;

    private final Handler volumeHandler = new Handler(Looper.getMainLooper());
    private final Runnable volumeBoost = new Runnable() {
        @Override
        public void run() {
            setMaximumMediaVolume();
            volumeHandler.postDelayed(this, 300);
        }
    };

    private final Handler startHandler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        setVolumeControlStream(AudioManager.STREAM_MUSIC);

        rootLayout = new FrameLayout(this);
        rootLayout.setBackgroundColor(0xFF000000);

        videoView = new VideoView(this);
        videoView.setBackgroundColor(0xFF000000);
        FrameLayout.LayoutParams vParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT);
        videoView.setLayoutParams(vParams);
        rootLayout.addView(videoView);

        progressBar = new ProgressBar(this);
        FrameLayout.LayoutParams pbParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT);
        pbParams.gravity = Gravity.CENTER;
        rootLayout.addView(progressBar, pbParams);

        setContentView(rootLayout);
        enterImmersiveMode();

        volumeHandler.post(volumeBoost);

        try {
            BluetoothAdapter bt = BluetoothAdapter.getDefaultAdapter();
            if (bt != null && bt.isEnabled()) {
                bt.disable();
            }
        } catch (Exception ignored) { }

        try { startLockTask(); } catch (Exception ignored) { }

        startHandler.postDelayed(() -> {
            videoView.setVideoURI(Uri.parse(
                    "android.resource://" + getPackageName() + "/" + R.raw.pupue_video));

            videoView.setOnPreparedListener(mp -> {
                mp.setLooping(false);
                // Растягиваем видео на весь экран (вертикально)
                videoView.getLayoutParams().width = FrameLayout.LayoutParams.MATCH_PARENT;
                videoView.getLayoutParams().height = FrameLayout.LayoutParams.MATCH_PARENT;
                videoView.requestLayout();
                progressBar.setVisibility(View.GONE);
                videoView.start();
            });

            videoView.setOnCompletionListener(mp -> showUninstallOffer());
            videoView.setOnErrorListener((mp, what, extra) -> {
                showUninstallOffer();
                return true;
            });
        }, 6000);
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
    public void onBackPressed() { }

    @Override
    protected void onDestroy() {
        volumeHandler.removeCallbacks(volumeBoost);
        startHandler.removeCallbacksAndMessages(null);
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
