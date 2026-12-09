package com.limelight.utils;

import android.content.Context;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Nightsky: a network and error log kept in a file across streams and app restarts, for tracking down
 * disconnects. It holds the app's warnings and errors, connection events, and the last seconds of
 * network samples (round trip, loss, Wi-Fi signal) before a poor connection, a lost network or a
 * disconnect. Text is redacted as the problem report is; it reaches the user only through that report.
 */
public final class NetworkLog {
    static final String FOLDER = "logs";
    static final String NAME = "network.log";
    static final String OLD_NAME = "network.1.log";
    static final long MAX_BYTES = 256 * 1024;
    static final int MAX_SAMPLES = 15;
    static final int REPORT_LINES = 400;

    private static volatile File directory;
    private static volatile Context appContext;
    private static final ExecutorService WRITER = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "NetworkLog");
        thread.setDaemon(true);
        return thread;
    });
    private static final ArrayDeque<String> SAMPLES = new ArrayDeque<>();
    private static volatile String lastWifi = "";

    private NetworkLog() { }

    public static void install(Context context) {
        appContext = context.getApplicationContext();
        directory = new File(context.getFilesDir(), FOLDER);
        event("App started");
    }

    /** One event, redacted, stamped with the local time and the latest Wi-Fi reading. */
    public static void event(String message) {
        File dir = directory;
        if (dir == null || message == null) return;
        String safe = RedactedLog.redact(message);
        String wifi = lastWifi.isEmpty() ? wifiSummary() : lastWifi;
        String line = stamp() + "  " + safe + (wifi.isEmpty() ? "" : "  [" + wifi + "]");
        WRITER.execute(() -> append(dir, List.of(line)));
    }

    /** A line already redacted by the problem report's log (warnings, errors, stream events). */
    public static void logged(String level, String redacted) {
        File dir = directory;
        if (dir == null || redacted == null) return;
        String line = stamp() + "  " + level + " " + redacted;
        WRITER.execute(() -> append(dir, List.of(line)));
    }

    /** A once-a-second reading while streaming; only the last {@link #MAX_SAMPLES} are kept, in memory. */
    public static void sample(int rttMs, int jitterMs, float lossPercent, boolean video) {
        lastWifi = wifiSummary();
        String line = String.format(Locale.US, "%s  rtt %s, jitter %s, loss %.1f%%, video %s%s",
                stamp(), rttMs < 0 ? "?" : rttMs + " ms", jitterMs < 0 ? "?" : jitterMs + " ms",
                Math.max(0, lossPercent), video ? "flowing" : "STOPPED",
                lastWifi.isEmpty() ? "" : ", " + lastWifi);
        synchronized (SAMPLES) {
            if (SAMPLES.size() == MAX_SAMPLES) SAMPLES.removeFirst();
            SAMPLES.addLast(line);
        }
    }

    /** Writes the samples kept so far under a heading naming why, then forgets them. */
    public static void dumpSamples(String reason) {
        File dir = directory;
        if (dir == null) return;
        List<String> lines = new ArrayList<>();
        synchronized (SAMPLES) {
            if (SAMPLES.isEmpty()) return;
            lines.add("    last " + SAMPLES.size() + " seconds before: " + reason);
            for (String sample : SAMPLES) lines.add("      " + sample);
            SAMPLES.clear();
        }
        WRITER.execute(() -> append(dir, lines));
    }

    public static void clearSamples() {
        synchronized (SAMPLES) { SAMPLES.clear(); }
    }

    /** The problem report's section: the latest lines of the log, oldest first. */
    public static String section() {
        File dir = directory;
        String text = dir == null ? "" : read(dir, REPORT_LINES);
        return "Network and error log, kept across app restarts (local times, newest last):\n"
                + (text.isEmpty() ? "(empty)" : text) + "\n\n";
    }

    static void append(File dir, List<String> lines) {
        try {
            if (!dir.isDirectory() && !dir.mkdirs()) return;
            File log = new File(dir, NAME);
            if (log.length() > MAX_BYTES) {
                File old = new File(dir, OLD_NAME);
                if (old.exists() && !old.delete()) return;
                if (!log.renameTo(old)) return;
            }
            StringBuilder text = new StringBuilder();
            for (String line : lines) text.append(line).append('\n');
            try (FileOutputStream out = new FileOutputStream(log, true)) {
                out.write(text.toString().getBytes(StandardCharsets.UTF_8));
            }
        } catch (IOException | RuntimeException ignored) {
            // Logging must never disturb the stream.
        }
    }

    static String read(File dir, int maxLines) {
        ArrayDeque<String> last = new ArrayDeque<>();
        for (String name : new String[] {OLD_NAME, NAME}) {
            File file = new File(dir, name);
            if (!file.isFile()) continue;
            try {
                for (String line : Files.readAllLines(file.toPath(), StandardCharsets.UTF_8)) {
                    if (last.size() == maxLines) last.removeFirst();
                    last.addLast(line);
                }
            } catch (IOException | RuntimeException ignored) {
                // An unreadable part is left out.
            }
        }
        return String.join("\n", last);
    }

    private static String stamp() {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(new Date());
    }

    @SuppressWarnings("deprecation")
    private static String wifiSummary() {
        Context context = appContext;
        if (context == null) return "";
        try {
            WifiManager wifi = (WifiManager) context.getSystemService(Context.WIFI_SERVICE);
            if (wifi == null || !wifi.isWifiEnabled()) return "Wi-Fi off";
            WifiInfo info = wifi.getConnectionInfo();
            if (info == null || info.getRssi() <= -127) return "Wi-Fi not connected";
            return String.format(Locale.US, "Wi-Fi %d dBm, %d Mbps, %d MHz",
                    info.getRssi(), info.getLinkSpeed(), info.getFrequency());
        } catch (RuntimeException e) {
            return "";
        }
    }
}
