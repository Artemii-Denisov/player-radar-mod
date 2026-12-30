package com.playerradar;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.text.TextColor;
import org.joml.Matrix3x2fStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

public class RadarCore {

    public record Entry(String name, int x, int y, int z, int dist, boolean invisible) {}

    private static final Pattern VALID_MC_NAME = Pattern.compile("^[A-Za-z0-9_]{3,16}$");
    private static final RadarCore INSTANCE = new RadarCore();
    private final Set<UUID> seenPlayers = new HashSet<>();
    private String lastWorldKey = "";

    public static RadarCore get() {
        return INSTANCE;
    }

    public void reset() {
        seenPlayers.clear();
        lastWorldKey = "";
    }

    private static final int MAX_TRACK_DIST = 300;

    private boolean isValidTrackedPlayer(MinecraftClient client, ClientPlayNetworkHandler net, RadarConfig cfg, AbstractClientPlayerEntity p) {
        if (p == client.player) return false;
        if (p.isRemoved() || !p.isAlive()) return false;
        if (p.isInvisible() && !cfg.showInvisible) return false;
        if (net != null && net.getPlayerListEntry(p.getUuid()) == null) return false;

        String name = p.getName().getString();
        if (name == null || !VALID_MC_NAME.matcher(name).matches()) return false;

        int cx = ((int) Math.floor(p.getX())) >> 4;
        int cz = ((int) Math.floor(p.getZ())) >> 4;
        if (!client.world.getChunkManager().isChunkLoaded(cx, cz)) return false;

        return client.player.distanceTo(p) <= MAX_TRACK_DIST;
    }

    public List<Entry> getNearbyPlayers(MinecraftClient client) {
        List<Entry> result = new ArrayList<>();
        if (client == null || client.world == null || client.player == null) return result;
        ClientPlayNetworkHandler net = client.getNetworkHandler();

        RadarConfig cfg = RadarConfig.get();
        for (AbstractClientPlayerEntity p : client.world.getPlayers()) {
            if (!isValidTrackedPlayer(client, net, cfg, p)) continue;

            String name = p.getName().getString();
            int px = (int) Math.floor(p.getX());
            int py = (int) Math.floor(p.getY());
            int pz = (int) Math.floor(p.getZ());
            int dist = (int) Math.round(client.player.distanceTo(p));
            result.add(new Entry(name, px, py, pz, dist, p.isInvisible()));
        }

        result.sort(Comparator.comparingInt(Entry::dist));
        return result;
    }

    public void onClientTick(MinecraftClient client) {
        if (client == null || client.world == null || client.player == null) {
            seenPlayers.clear();
            lastWorldKey = "";
            return;
        }

        String worldKey = client.world.getRegistryKey().getValue().toString();
        if (!worldKey.equals(lastWorldKey)) {
            seenPlayers.clear();
            lastWorldKey = worldKey;
        }

        RadarConfig cfg = RadarConfig.get();
        if (!cfg.enabled) {
            seenPlayers.clear();
            return;
        }

        ClientPlayNetworkHandler net = client.getNetworkHandler();
        Set<UUID> currentUuids = new HashSet<>();

        for (AbstractClientPlayerEntity p : client.world.getPlayers()) {
            if (!isValidTrackedPlayer(client, net, cfg, p)) continue;

            String name = p.getName().getString();
            boolean invis = p.isInvisible();
            UUID id = p.getUuid();
            currentUuids.add(id);

            if (!seenPlayers.contains(id)) {
                int px = (int) Math.floor(p.getX());
                int py = (int) Math.floor(p.getY());
                int pz = (int) Math.floor(p.getZ());
                int dist = (int) Math.round(client.player.distanceTo(p));
                String coords = px + " " + py + " " + pz;

                RadarHistory.get().recordSighting(name, px, py, pz, worldKey, invis);

                if (cfg.soundAlert) {
                    client.player.playSound(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 0.7f, py < 50 ? 1.45f : 1.15f);
                }

                if (cfg.chatAlert) {
                    MutableText prefix = Text.literal("[Radar] ")
                            .setStyle(Style.EMPTY.withColor(TextColor.fromRgb(0x38BDF8)));
                    MutableText namePart = Text.literal(name + (invis ? " [INVIS] " : " "))
                            .setStyle(Style.EMPTY.withColor(TextColor.fromRgb(invis ? 0xC084FC : 0xFFFFFF)));
                    MutableText coordPart = Text.literal("[" + coords + "]")
                            .setStyle(Style.EMPTY
                                    .withColor(TextColor.fromRgb(py < 50 ? 0xFBBF24 : 0x4ADE80))
                                    .withBold(true)
                                    .withClickEvent(new ClickEvent.CopyToClipboard(coords))
                                    .withHoverEvent(new HoverEvent.ShowText(Text.literal("Нажмите, чтобы скопировать: " + coords))));
                    MutableText distPart = Text.literal(" (" + dist + "м)")
                            .setStyle(Style.EMPTY.withColor(TextColor.fromRgb(0x94A3B8)));
                    MutableText markPart = Text.literal(" [+Метка]")
                            .setStyle(Style.EMPTY
                                    .withColor(TextColor.fromRgb(0x38BDF8))
                                    .withClickEvent(new ClickEvent.RunCommand("/radar mark " + name + " " + px + " " + py + " " + pz))
                                    .withHoverEvent(new HoverEvent.ShowText(Text.literal("Поставить 3D-маркер на " + coords))));

                    client.player.sendMessage(prefix.append(namePart).append(coordPart).append(distPart).append(markPart), false);
                }
            }
        }

        seenPlayers.clear();
        seenPlayers.addAll(currentUuids);
    }

    public void renderHud(DrawContext context, boolean editing) {
        MinecraftClient client = MinecraftClient.getInstance();
        RadarConfig cfg = RadarConfig.get();
        if (!cfg.enabled && !editing) return;
        if (client.options.hudHidden && !editing) return;

        List<Entry> players = getNearbyPlayers(client);
        if (players.isEmpty() && !editing) return;

        TextRenderer tr = client.textRenderer;
        int maxRows = Math.min(10, players.size());
        int boxW = getBoxWidth(tr, players, maxRows);
        int boxH = getBoxHeight(maxRows);
        float sc = Math.max(0.5f, Math.min(2.0f, cfg.scale));

        Matrix3x2fStack m = context.getMatrices();
        m.pushMatrix();
        m.translate(cfg.x, cfg.y);
        m.scale(sc, sc);

        context.fill(0, 0, boxW, boxH, 0xB00F172A);
        int border = editing ? 0xFFFBBF24 : 0xFF334155;
        context.fill(0, 0, boxW, 1, border);
        context.fill(0, boxH - 1, boxW, boxH, border);
        context.fill(0, 0, 1, boxH, border);
        context.fill(boxW - 1, 0, boxW, boxH, border);

        String header = players.isEmpty() ? "Player Radar (пусто)" : "Игроки рядом (" + players.size() + ")";
        m.pushMatrix();
        m.translate(5, 4);
        m.scale(0.8f, 0.8f);
        context.drawText(tr, Text.literal(header), 0, 0, 0xFF38BDF8, false);
        m.popMatrix();

        for (int i = 0; i < maxRows; i++) {
            Entry e = players.get(i);
            String line = e.name() + (e.invisible() ? " [INV]" : "") + "  " + e.x() + " " + e.y() + " " + e.z() + " (" + e.dist() + "м)";
            int col = e.invisible() ? 0xFFC084FC : (e.y() < 50 ? 0xFFFBBF24 : 0xFFE2E8F0);
            m.pushMatrix();
            m.translate(5, 14 + i * 10);
            m.scale(0.75f, 0.75f);
            context.drawText(tr, Text.literal(line), 0, 0, col, false);
            m.popMatrix();
        }

        m.popMatrix();
    }

    public int getBoxWidth(TextRenderer tr, List<Entry> players, int maxRows) {
        int w = 120;
        for (int i = 0; i < maxRows; i++) {
            Entry e = players.get(i);
            String line = e.name() + (e.invisible() ? " [INV]" : "") + "  " + e.x() + " " + e.y() + " " + e.z() + " (" + e.dist() + "м)";
            int lw = (int) (tr.getWidth(line) * 0.75f) + 12;
            if (lw > w) w = lw;
        }
        return w;
    }

    public int getBoxHeight(int maxRows) {
        return maxRows == 0 ? 18 : (16 + maxRows * 10);
    }
}
