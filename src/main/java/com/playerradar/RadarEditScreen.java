package com.playerradar;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;

import java.util.List;

public class RadarEditScreen extends Screen {
    private boolean dragging = false;
    private double dragOffsetX, dragOffsetY;

    public RadarEditScreen() {
        super(Text.literal("Player Radar Editor"));
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        // Keep game world visible while positioning radar
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        RadarConfig cfg = RadarConfig.get();
        String hint = "Редактор Player Radar: ЛКМ — перетащить | Колёсико — размер ("
                + Math.round(cfg.scale * 100) + "%) | ESC — сохранить";
        context.drawCenteredTextWithShadow(textRenderer, hint, this.width / 2, 12, 0xFFFBBF24);
        RadarCore.get().renderHud(context, true);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() == 0) {
            RadarConfig cfg = RadarConfig.get();
            List<RadarCore.Entry> players = RadarCore.get().getNearbyPlayers(client);
            int maxRows = Math.min(10, players.size());
            float sc = Math.max(0.5f, Math.min(2.0f, cfg.scale));
            int w = Math.round(RadarCore.get().getBoxWidth(textRenderer, players, maxRows) * sc);
            int h = Math.round(RadarCore.get().getBoxHeight(maxRows) * sc);

            if (click.x() >= cfg.x && click.x() <= cfg.x + w && click.y() >= cfg.y && click.y() <= cfg.y + h) {
                dragging = true;
                dragOffsetX = click.x() - cfg.x;
                dragOffsetY = click.y() - cfg.y;
                return true;
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseDragged(Click click, double deltaX, double deltaY) {
        if (dragging && click.button() == 0) {
            RadarConfig cfg = RadarConfig.get();
            cfg.x = (int) Math.round(click.x() - dragOffsetX);
            cfg.y = (int) Math.round(click.y() - dragOffsetY);
            return true;
        }
        return super.mouseDragged(click, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (dragging) {
            dragging = false;
            RadarConfig.get().save();
            return true;
        }
        return super.mouseReleased(click);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        RadarConfig cfg = RadarConfig.get();
        float delta = verticalAmount > 0 ? 0.1f : -0.1f;
        cfg.scale = Math.round(MathHelper.clamp(cfg.scale + delta, 0.5f, 2.0f) * 10f) / 10f;
        cfg.save();
        return true;
    }

    @Override
    public void close() {
        RadarConfig.get().save();
        super.close();
    }
}
