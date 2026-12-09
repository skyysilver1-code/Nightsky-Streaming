package com.limelight;

import android.app.Application;
import android.content.Context;

import com.limelight.utils.CrashCapture;

public class NightjarApplication extends Application {
    private CrashCapture crashCapture;

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(base);
        crashCapture = new CrashCapture(this);
        crashCapture.installHandler();
    }

    @Override
    public void onCreate() {
        super.onCreate();
        crashCapture.start(this);
        try { com.limelight.utils.NetworkLog.install(this); } catch (RuntimeException ignored) { }
        com.limelight.pin.PinGate.install(this);
        com.limelight.console.OpenPlay.install(this);
        com.limelight.console.SetupCard.atStart(this);
    }
}
