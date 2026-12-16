package com.limelight.console;

import android.app.Activity;
import android.app.Application;
import android.content.ComponentCallbacks2;
import android.content.Context;
import android.content.res.Configuration;
import android.os.Bundle;

import com.limelight.grid.assets.MemoryAssetLoader;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Nightsky: frees decoded covers when Android asks for memory and when a stream opens. Nightjar 7.9 does this from its
 * hero art loader, which Nightsky's home screens do not have.
 */
final class CoverMemory {
    private static final AtomicBoolean REGISTERED = new AtomicBoolean();

    private CoverMemory() {}

    static void register(Context context) {
        if (!(context instanceof Application) || !REGISTERED.compareAndSet(false, true)) return;
        Application app = (Application) context;
        app.registerComponentCallbacks(new ComponentCallbacks2() {
            @Override public void onTrimMemory(int level) { trim(level); }
            @Override public void onConfigurationChanged(Configuration newConfig) {}
            @Override public void onLowMemory() { trim(TRIM_MEMORY_COMPLETE); }
        });
        app.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
            @Override public void onActivityCreated(Activity activity, Bundle savedInstanceState) {
                if (activity instanceof com.limelight.Game) free(false);
            }
            @Override public void onActivityStarted(Activity activity) {}
            @Override public void onActivityResumed(Activity activity) {}
            @Override public void onActivityPaused(Activity activity) {}
            @Override public void onActivityStopped(Activity activity) {}
            @Override public void onActivitySaveInstanceState(Activity activity, Bundle outState) {}
            @Override public void onActivityDestroyed(Activity activity) {}
        });
    }

    static void trim(int level) {
        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN
                || level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW
                || level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL) {
            free(level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND
                    || level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL);
        } else if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_MODERATE) {
            CoverLoaders.trimMemoryCache(8 * 1024 * 1024);
            MemoryAssetLoader.trimMemory(false);
        }
    }

    private static void free(boolean everything) {
        CoverLoaders.clearMemoryCache();
        MemoryAssetLoader.trimMemory(everything);
    }
}
