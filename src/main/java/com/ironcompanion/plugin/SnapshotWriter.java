package com.ironcompanion.plugin;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Map;

/** Serializes and atomically writes the snapshot JSON consumed by the Ironman Companion app. */
final class SnapshotWriter {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String DEFAULT_PATH = "~/.runelite/ironman-companion/state.json";

    private SnapshotWriter() {
    }

    static final class SkillEntry {
        final int level;
        final int boostedLevel;
        final long xp;

        SkillEntry(int level, int boostedLevel, long xp) {
            this.level = level;
            this.boostedLevel = boostedLevel;
            this.xp = xp;
        }
    }

    static final class ItemEntry {
        final int id;
        final int quantity;

        ItemEntry(int id, int quantity) {
            this.id = id;
            this.quantity = quantity;
        }
    }

    static final class Snapshot {
        final int version = 1;
        String generatedAt;
        boolean loggedIn;
        Map<String, SkillEntry> skills;
        List<ItemEntry> inventory;
        List<ItemEntry> equipment;
        List<ItemEntry> bank;
        boolean bankKnown;
        List<String> questsFinished;
        List<String> questsInProgress;
    }

    static Path resolvePath(String raw, String home) {
        String trimmed = raw == null ? "" : raw.trim();
        if (trimmed.isEmpty()) {
            trimmed = DEFAULT_PATH;
        }
        String expanded;
        if (trimmed.equals("~")) {
            expanded = home;
        } else if (trimmed.startsWith("~/")) {
            expanded = home + trimmed.substring(1);
        } else {
            expanded = trimmed;
        }
        return Paths.get(expanded);
    }

    static String encode(Snapshot snapshot) {
        return GSON.toJson(snapshot);
    }

    static void write(Snapshot snapshot, Path path) throws IOException {
        Path absolute = path.toAbsolutePath();
        Path directory = absolute.getParent();
        if (directory != null) {
            Files.createDirectories(directory);
        }
        Path temp = Files.createTempFile(directory, "state-", ".tmp");
        try {
            Files.write(temp, encode(snapshot).getBytes(StandardCharsets.UTF_8));
            try {
                Files.move(temp, absolute, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, absolute, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
