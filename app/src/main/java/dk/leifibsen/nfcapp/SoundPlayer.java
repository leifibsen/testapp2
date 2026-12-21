package dk.leifibsen.nfcapp;

import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Handler;
import android.os.Looper;

final class SoundPlayer {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private ToneGenerator toneGenerator;

    void playOk() {
        play(ToneGenerator.TONE_PROP_ACK, 150);
    }

    void playError() {
        play(ToneGenerator.TONE_PROP_NACK, 300);
    }

    void release() {
        handler.removeCallbacksAndMessages(null);
        if (toneGenerator != null) {
            toneGenerator.release();
            toneGenerator = null;
        }
    }

    private void play(int tone, int duration) {
        release();
        try {
            ToneGenerator generator = new ToneGenerator(AudioManager.STREAM_NOTIFICATION, 100);
            toneGenerator = generator;
            generator.startTone(tone, duration);
            handler.postDelayed(() -> {
                if (toneGenerator == generator) {
                    generator.release();
                    toneGenerator = null;
                }
            }, duration + 150L);
        } catch (RuntimeException exception) {
            release();
        }
    }
}
