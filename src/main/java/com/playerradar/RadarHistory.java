package com.playerradar;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.fabricmc.loader.api.FabricLoader;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.lang.reflect.Type;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class RadarHistory {
    private static final File FILE = FabricLoader.getInstance().getConfigDir().resolve("playerradar_history.json").toFile();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final int MAX_ENTRIES = 100;
    private static final SimpleDateFormat TIME_FMT = new SimpleDateFormat("dd.MM HH:mm", Locale.ROOT);
    private static RadarHistory instance;

    public static class Record {
        public String name;
        public int x, y, z;
        public String world;
        public long timestamp;
        public boolean invisible;

        public Record() {}

        public Record(String name, int x, int y, int z, String world, long timestamp, boolean invisible) {
            this.name = name;
            this.x = x;
            this.y = y;
            this.z = z;
            this.world = world;
            this.timestamp = timestamp;
            this.invisible = invisible;
        }

        public String formattedTime() {
            return TIME_FMT.format(new Date(timestamp));
        }

        public String shortWorld() {
            if (world == null) return "";
            if (world.contains("nether")) return "Nether";
            if (world.contains("end")) return "End";
            return "World";
        }
    }

    private List<Record> records = new ArrayList<>();

    public static RadarHistory get() {
        if (instance == null) {
            instance = new RadarHistory();
            instance.load();
        }
        return instance;
    }

    public void recordSighting(String name, int x, int y, int z, String world, boolean invisible) {
        long now = System.currentTimeMillis();
        // Avoid spamming duplicates if the same player was just recorded nearby within 2 minutes
        for (int i = records.size() - 1; i >= Math.max(0, records.size() - 15); i--) {
            Record r = records.get(i);
            if (r.name != null && r.name.equalsIgnoreCase(name) && world.equals(r.world)) {
                int dx = Math.abs(r.x - x);
                int dy = Math.abs(r.y - y);
                int dz = Math.abs(r.z - z);
                if (now - r.timestamp < 120_000 && dx < 12 && dy < 8 && dz < 12) {
                    // Update latest position & timestamp in place
                    r.x = x; r.y = y; r.z = z;
                    r.timestamp = now;
                    r.invisible = r.invisible || invisible;
                    save();
                    return;
                }
                break;
            }
        }

        records.add(new Record(name, x, y, z, world, now, invisible));
        while (records.size() > MAX_ENTRIES) {
            records.remove(0);
        }
        save();
    }

    public List<Record> getRecent(int limit, String nameFilter) {
        List<Record> out = new ArrayList<>();
        String filter = nameFilter == null ? "" : nameFilter.trim().toLowerCase(Locale.ROOT);
        for (int i = records.size() - 1; i >= 0 && out.size() < limit; i--) {
            Record r = records.get(i);
            if (filter.isEmpty() || (r.name != null && r.name.toLowerCase(Locale.ROOT).contains(filter))) {
                out.add(r);
            }
        }
        return out;
    }

    public int size() {
        return records.size();
    }

    public void clear() {
        records.clear();
        save();
    }

    public void load() {
        if (!FILE.exists()) return;
        try (FileReader r = new FileReader(FILE)) {
            Type listType = new TypeToken<ArrayList<Record>>() {}.getType();
            List<Record> loaded = GSON.fromJson(r, listType);
            if (loaded != null) {
                this.records = loaded;
            }
        } catch (Exception ignored) {
        }
    }

    public void save() {
        try (FileWriter w = new FileWriter(FILE)) {
            GSON.toJson(records, w);
        } catch (Exception ignored) {
        }
    }
}
