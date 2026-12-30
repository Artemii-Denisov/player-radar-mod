package com.playerradar;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.Camera;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix3x2fStack;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;

public class RadarMarkers {

    public static class Marker {
        public String name;
        public int x, y, z;
        public String world;
        public int color;
        public boolean visible = true;

        public Marker() {}

        public Marker(String name, int x, int y, int z, String world, int color) {
            this.name = name;
            this.x = x;
            this.y = y;
            this.z = z;
            this.world = world;
            this.color = color;
            this.visible = true;
        }

        public String shortWorld() {
            if (world == null) return "";
            if (world.contains("nether")) return "Ад";
            if (world.contains("end")) return "Энд";
            return "Мир";
        }
    }

    private static final int MAX_MARKERS = 50;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final File FILE = FabricLoader.getInstance().getConfigDir().resolve("playerradar_markers.json").toFile();
    private static RadarMarkers INSTANCE;

    private final List<Marker> markers = new ArrayList<>();

    public static RadarMarkers get() {
        if (INSTANCE == null) {
            INSTANCE = new RadarMarkers();
            INSTANCE.load();
        }
        return INSTANCE;
    }

    private void load() {
        if (!FILE.exists()) return;
        try (FileReader r = new FileReader(FILE)) {
            Type t = new TypeToken<List<Marker>>() {}.getType();
            List<Marker> loaded = GSON.fromJson(r, t);
            if (loaded != null) {
                markers.clear();
                markers.addAll(loaded);
            }
        } catch (Exception ignored) {}
    }

    public void save() {
        try (FileWriter w = new FileWriter(FILE)) {
            GSON.toJson(markers, w);
        } catch (Exception ignored) {}
    }

    /**
     * Toggles a marker at the given coordinates/world.
     * @return true if added, false if removed.
     */
    public synchronized boolean toggleAt(String name, int x, int y, int z, String world, int color) {
        String w = world == null ? "minecraft:overworld" : world;
        for (int i = 0; i < markers.size(); i++) {
            Marker m = markers.get(i);
            if (m.x == x && m.y == y && m.z == z && w.equals(m.world)) {
                markers.remove(i);
                save();
                return false;
            }
        }
        markers.add(0, new Marker(name, x, y, z, w, color));
        while (markers.size() > MAX_MARKERS) {
            markers.remove(markers.size() - 1);
        }
        save();
        return true;
    }

    public synchronized void addOrUpdate(String name, int x, int y, int z, String world, int color) {
        String w = world == null ? "minecraft:overworld" : world;
        markers.removeIf(m -> m.x == x && m.y == y && m.z == z && w.equals(m.world));
        markers.add(0, new Marker(name, x, y, z, w, color));
        while (markers.size() > MAX_MARKERS) {
            markers.remove(markers.size() - 1);
        }
        save();
    }

    public synchronized boolean hasMarkerAt(int x, int y, int z, String world) {
        String w = world == null ? "minecraft:overworld" : world;
        for (Marker m : markers) {
            if (m.x == x && m.y == y && m.z == z && w.equals(m.world)) return true;
        }
        return false;
    }

    public synchronized List<Marker> getAll() {
        return new ArrayList<>(markers);
    }

    public synchronized void remove(int index) {
        if (index >= 0 && index < markers.size()) {
            markers.remove(index);
            save();
        }
    }

    public synchronized void toggleVisible(int index) {
        if (index >= 0 && index < markers.size()) {
            markers.get(index).visible = !markers.get(index).visible;
            save();
        }
    }

    public synchronized void clear() {
        markers.clear();
        save();
    }

    public void renderWorldMarkers(DrawContext context, MinecraftClient client) {
        if (client == null || client.world == null || client.player == null) return;
        if (client.options.hudHidden) return;

        List<Marker> list = getAll();
        if (list.isEmpty()) return;

        String curWorld = client.world.getRegistryKey().getValue().toString();
        Camera camera = client.gameRenderer.getCamera();
        Vec3d camPos = camera.getCameraPos();
        Quaternionf invRot = new Quaternionf(camera.getRotation()).conjugate();
        float fov = client.options.getFov().getValue().floatValue();
        Matrix4f proj = client.gameRenderer.getBasicProjectionMatrix(fov);

        int sw = client.getWindow().getScaledWidth();
        int sh = client.getWindow().getScaledHeight();
        TextRenderer tr = client.textRenderer;
        Matrix3x2fStack matrices = context.getMatrices();

        for (Marker m : list) {
            if (!m.visible) continue;
            if (m.world != null && !m.world.equals(curWorld)) continue;

            double tx = m.x + 0.5;
            double ty = m.y + 1.5;
            double tz = m.z + 0.5;

            Vector3f view = new Vector3f((float) (tx - camPos.x), (float) (ty - camPos.y), (float) (tz - camPos.z));
            invRot.transform(view);
            if (view.z >= -0.05f) continue; // behind camera

            Vector4f clip = new Vector4f(view.x, view.y, view.z, 1.0f);
            proj.transform(clip);
            if (clip.w <= 0.001f) continue;

            float ndcX = clip.x / clip.w;
            float ndcY = clip.y / clip.w;
            float sx = (ndcX + 1.0f) * 0.5f * sw;
            float sy = (1.0f - ndcY) * 0.5f * sh;

            if (sx < -60 || sx > sw + 60 || sy < -30 || sy > sh + 30) continue;

            int dist = (int) Math.round(camPos.distanceTo(new Vec3d(tx, m.y + 0.5, tz)));
            String label = m.name + " (" + dist + "м)";
            boolean nearCenter = Math.hypot(sx - sw / 2.0, sy - sh / 2.0) < 70.0;
            String coordLine = m.x + " " + m.y + " " + m.z;

            int col = (m.color & 0x00FFFFFF) | 0xFF000000;
            float scale = 0.75f;
            int textW = tr.getWidth(label);
            int subW = nearCenter ? tr.getWidth(coordLine) : 0;
            int boxW = Math.max(textW, subW) + 14;
            int boxH = nearCenter ? 21 : 12;

            matrices.pushMatrix();
            matrices.translate(sx, sy);
            matrices.scale(scale, scale);

            int bx = -boxW / 2;
            int by = -boxH / 2;
            context.fill(bx, by, bx + boxW, by + boxH, 0xB80F172A);
            context.fill(bx, by, bx + boxW, by + 1, col);
            context.fill(bx, by + boxH - 1, bx + boxW, by + boxH, col);
            context.fill(bx, by, bx + 1, by + boxH, col);
            context.fill(bx + boxW - 1, by, bx + boxW, by + boxH, col);

            // Colored diamond indicator
            context.fill(bx + 3, by + 3, bx + 7, by + 7, col);
            context.drawText(tr, Text.literal(label), bx + 10, by + 2, 0xFFFFFFFF, false);
            if (nearCenter) {
                context.drawText(tr, Text.literal(coordLine), bx + 10, by + 11, 0xFF94A3B8, false);
            }

            matrices.popMatrix();
        }
    }
}
