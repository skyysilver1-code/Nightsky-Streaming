package com.limelight.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class NetworkLogTest {
    @Rule public TemporaryFolder temp = new TemporaryFolder();

    @Test public void keepsLinesAcrossWritesOldestFirst() {
        File dir = new File(temp.getRoot(), NetworkLog.FOLDER);
        NetworkLog.append(dir, List.of("first"));
        NetworkLog.append(dir, List.of("second", "third"));
        assertEquals("first\nsecond\nthird", NetworkLog.read(dir, 10));
        assertEquals("second\nthird", NetworkLog.read(dir, 2));
    }

    @Test public void rollsOverPastTheCapAndStillReadsBothParts() {
        File dir = temp.getRoot();
        List<String> big = new ArrayList<>();
        String filler = "x".repeat(1000);
        for (int i = 0; i < NetworkLog.MAX_BYTES / 1000 + 5; i++) big.add(filler);
        NetworkLog.append(dir, big);
        NetworkLog.append(dir, List.of("after the roll"));
        assertTrue(new File(dir, NetworkLog.OLD_NAME).isFile());
        assertTrue(new File(dir, NetworkLog.NAME).length() < NetworkLog.MAX_BYTES);
        String text = NetworkLog.read(dir, 3);
        assertTrue(text.endsWith("after the roll"));
        assertEquals(3, text.split("\n").length);
    }

    @Test public void emptyFolderReadsAsNothing() {
        assertEquals("", NetworkLog.read(new File(temp.getRoot(), "missing"), 10));
        assertFalse(new File(temp.getRoot(), "missing").exists());
    }
}
