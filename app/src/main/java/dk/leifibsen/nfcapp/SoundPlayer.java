package dk.leifibsen.nfcapp;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.net.Uri;

import java.io.IOException;

final class SoundPlayer {
    private final Context context;
    private MediaPlayer mediaPlayer;

    SoundPlayer(Context context) {
        this.context = context.getApplicationContext();
    }

    void playOk() {
        play(R.raw.ok);
    }

    void playError() {
        play(R.raw.error);
    }

    void release() {
        release(mediaPlayer);
    }

    private void play(int soundId) {
        release();
        try {
            MediaPlayer player = new MediaPlayer();
            mediaPlayer = player;
            player.setDataSource(context, Uri.parse(
                    "android.resource://" + context.getPackageName() + "/" + soundId));
            player.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build());
            player.setVolume(1.0f, 1.0f);
            player.prepare();
            player.setOnCompletionListener(this::release);
            player.setOnErrorListener((failed, what, extra) -> {
                release(failed);
                return true;
            });
            player.start();
        } catch (IOException | RuntimeException exception) {
            release();
        }
    }

    private void release(MediaPlayer player) {
        if (player == null || mediaPlayer != player) {
            return;
        }
        try {
            player.release();
        } catch (RuntimeException ignored) {
        }
        mediaPlayer = null;
    }
}
