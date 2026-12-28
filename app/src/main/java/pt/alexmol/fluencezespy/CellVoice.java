package pt.alexmol.fluencezespy;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;

import java.util.Locale;

/**
 * Speaks with the voice of the device, music gets quieter meanwhile. If the device has no voice for the language, there
 * is a sound instead. Only for the main thread.
 */
final class CellVoice {

    private static final AudioAttributes SPEECH = new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build();

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Context context;
    private final AudioManager audio;
    private final AudioFocusRequest focus;
    //called if there is no voice, null = nothing more than the sound
    private Runnable onMissing = null;
    private TextToSpeech speech = null;
    private boolean ready = false;
    //music stays quiet until the last of several texts is over
    private volatile int lastText = 0;
    private String waitingText = null;
    private boolean waitingGerman;

    CellVoice(Context context) {
        this.context = context.getApplicationContext();
        audio = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(SPEECH)
                .build();
    }

    void setOnMissing(Runnable onMissing) {
        this.onMissing = onMissing;
    }

    void speak(String text, boolean german) {
        if (ready) {
            say(text, german);
            return;
        }
        waitingText = text;
        waitingGerman = german;
        if (speech == null) speech = new TextToSpeech(context, status -> handler.post(() -> onStarted(status)));
    }

    private void onStarted(int status) {
        //released meanwhile
        if (speech == null) return;
        ready = status == TextToSpeech.SUCCESS;
        String text = waitingText;
        waitingText = null;
        if (!ready) {
            //the next warning tries it again
            speech.shutdown();
            speech = null;
            playSound();
            return;
        }
        speech.setAudioAttributes(SPEECH);
        speech.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override
            public void onStart(String id) {
            }

            @Override
            public void onDone(String id) {
                if (id.equals("cells" + lastText)) audio.abandonAudioFocusRequest(focus);
            }

            @Override
            public void onError(String id) {
                onDone(id);
            }
        });
        if (text != null) say(text, waitingGerman);
    }

    private void say(String text, boolean german) {
        if (speech.setLanguage(german ? Locale.GERMANY : Locale.US) < TextToSpeech.LANG_AVAILABLE) {
            playSound();
            return;
        }
        audio.requestAudioFocus(focus);
        lastText++;
        if (speech.speak(text, TextToSpeech.QUEUE_ADD, null, "cells" + lastText) != TextToSpeech.SUCCESS) {
            audio.abandonAudioFocusRequest(focus);
            playSound();
        }
    }

    private void playSound() {
        Ringtone sound = RingtoneManager.getRingtone(context,
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION));
        if (sound != null) {
            sound.setAudioAttributes(SPEECH);
            sound.play();
        }
        if (onMissing != null) onMissing.run();
    }

    void release() {
        waitingText = null;
        ready = false;
        if (speech == null) return;
        speech.shutdown();
        speech = null;
        audio.abandonAudioFocusRequest(focus);
    }
}
