package com.limelight;

import android.content.Context;

import com.limelight.computers.HostCapabilityCache;
import com.limelight.nvstream.http.ComputerDetails;
import com.limelight.nvstream.http.NvApp;
import com.limelight.nvstream.http.NvHTTP;
import com.limelight.peanuts.TouchControls;
import com.limelight.preferences.PresetShortcuts;
import com.limelight.utils.CacheHelper;

import java.io.InputStream;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Nightsky: the games that have a gamepad or wheel layout of their own, from the PCs' saved game lists, so they can be
 * edited without a PC. A game's own layout goes before the layout of all games, so editing that one would not reach it.
 */
public final class ControlsEditorGames {
    private ControlsEditorGames() {}

    public record Entry(String name, String id) { }

    public static List<Entry> withOwnLayout(Context context) {
        List<Entry> out = new ArrayList<>();
        Set<String> own = TouchControls.gamesWithLayout(context);
        if (own.isEmpty()) return out;
        List<ComputerDetails> computers = PresetShortcuts.computers(context);
        for (ComputerDetails computer : computers) {
            try (InputStream in = CacheHelper.openCacheFileForInput(context.getCacheDir(), "applist", computer.uuid)) {
                String raw = CacheHelper.readInputStreamToString(in);
                if (raw.isEmpty()) continue;
                for (NvApp app : NvHTTP.getAppListByReader(new StringReader(raw), HostCapabilityCache.load(context, computer.uuid))) {
                    String id = GameThorControls.gamepadGameId(own, computer.uuid, app.getAppUuid(), app.getStableId(), app.getAppId());
                    if (own.contains(id)) {
                        out.add(new Entry(computers.size() > 1 ? app.getAppName() + " · " + computer.displayName() : app.getAppName(), id));
                    }
                }
            } catch (Exception e) {
                LimeLog.warning("Controls editor: no saved game list for a PC: " + e.getClass().getSimpleName());
            }
        }
        return out;
    }
}
