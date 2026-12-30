package com.playerradar;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;

public class RadarConfig {
    private static final File FILE = FabricLoader.getInstance().getConfigDir().resolve("playerradar.json").toFile();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static RadarConfig instance;

    public boolean enabled = true;
    public boolean chatAlert = true;
    public boolean soundAlert = true;
    public boolean showInvisible = true;
    public int x = 10;
    public int y = 170;
    public float scale = 1.0f;
    public boolean v2Init = true;

    public static RadarConfig get() {
        if (instance == null) {
            instance = new RadarConfig();
            instance.load();
        }
        return instance;
    }

    public void load() {
        if (!FILE.exists()) {
            save();
            return;
        }
        try (FileReader r = new FileReader(FILE)) {
            RadarConfig loaded = GSON.fromJson(r, RadarConfig.class);
            if (loaded != null) {
                this.enabled = loaded.enabled;
                this.chatAlert = loaded.chatAlert;
                this.soundAlert = loaded.v2Init ? loaded.soundAlert : true;
                this.showInvisible = loaded.showInvisible;
                this.x = loaded.x;
                this.y = loaded.y;
                this.scale = loaded.scale > 0.2f ? loaded.scale : 1.0f;
                this.v2Init = true;
            }
        } catch (Exception ignored) {
        }
    }

    public void save() {
        try (FileWriter w = new FileWriter(FILE)) {
            GSON.toJson(this, w);
        } catch (Exception ignored) {
        }
    }
}
