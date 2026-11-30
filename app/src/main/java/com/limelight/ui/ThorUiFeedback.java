package com.limelight.ui;

import android.content.Context;
import android.view.View;

/** Feedback for local bottom-screen editors, using the same saved options as streamed inputs. */
final class ThorUiFeedback {
    private final ThorBindings options;
    private final ThorHaptics haptics;
    private final ThorSounds sounds;

    ThorUiFeedback(Context context) {
        options = ThorBindings.load(context);
        haptics = new ThorHaptics(context);
        sounds = new ThorSounds(context);
    }

    void click(View view, Runnable action) {
        view.setSoundEffectsEnabled(false);
        view.setHapticFeedbackEnabled(false);
        view.setOnClickListener(v -> {
            haptics.pulse(options.haptics, options.hapticIntensity);
            sounds.play(options.sounds, options.soundVolume);
            action.run();
        });
    }
}
