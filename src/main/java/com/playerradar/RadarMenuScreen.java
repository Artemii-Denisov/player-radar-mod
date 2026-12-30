package com.playerradar;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix3x2fStack;

import java.util.List;

public class RadarMenuScreen extends Screen {

    private static final int WINDOW_WIDTH = 300;
    private static final int WINDOW_HEIGHT = 240;
    private static final int ROW_H = 26;

    private final Screen parent;
    private int activeTab = 0; // 0: History, 1: Markers, 2: Settings
    private TextFieldWidget searchField;
    private String searchQuery = "";
    private float scrollAmount = 0;

    public RadarMenuScreen(Screen parent) {
        super(Text.literal("Player Radar"));
        this.parent = parent;
    }

    /** Reflection entrypoint for optional AucHelper Pro integration */
    public static Screen createMenu(Screen parent) {
        return new RadarMenuScreen(parent);
    }

    private static class DarkButton extends ButtonWidget {
        private final boolean primary;
        private int customBg = -1;

        public DarkButton(int x, int y, int w, int h, String label, PressAction onPress, boolean primary) {
            super(x, y, w, h, net.minecraft.text.Text.literal(label), onPress, DEFAULT_NARRATION_SUPPLIER);
            this.primary = primary;
        }

        public void setCustomBg(int bg) { this.customBg = bg; }

        @Override
        protected void drawIcon(DrawContext context, int mouseX, int mouseY, float delta) {
            if (!this.visible) return;
            boolean h = isHovered();
            int bg;
            if (customBg != -1) bg = customBg;
            else if (primary) bg = h ? 0xFF2563EB : 0xFF3B82F6;
            else bg = h ? 0xFF334155 : 0xFF1E293B;

            int x = getX();
            int y = getY();
            context.fill(x, y, x + width, y + height, bg);
            int txt = primary ? 0xFFFFFFFF : 0xFFE2E8F0;
            context.drawCenteredTextWithShadow(MinecraftClient.getInstance().textRenderer, getMessage(), x + width / 2, y + (height - 8) / 2, txt);
        }
    }

    @Override
    protected void init() {
        boolean searchFocused = (this.getFocused() == searchField && searchField != null);
        TextFieldWidget oldSearch = (activeTab == 0) ? searchField : null;
        searchField = null;
        this.clearChildren();

        int x = (this.width - WINDOW_WIDTH) / 2;
        int y = (this.height - WINDOW_HEIGHT) / 2;
        int tabY = y - 28;

        int curTabX = x;
        if (parent != null) {
            addDrawableChild(new DarkButton(curTabX, tabY, 46, 24, "← Auc", b -> {
                if (client != null) client.setScreen(parent);
            }, false));
            curTabX += 50;
        }

        addDrawableChild(new DarkButton(curTabX, tabY, 58, 24, "История", b -> {
            activeTab = 0;
            scrollAmount = 0;
            init();
        }, activeTab == 0));
        curTabX += 62;

        addDrawableChild(new DarkButton(curTabX, tabY, 60, 24, "Маркеры", b -> {
            activeTab = 1;
            scrollAmount = 0;
            init();
        }, activeTab == 1));
        curTabX += 64;

        addDrawableChild(new DarkButton(curTabX, tabY, 68, 24, "Настройки", b -> {
            activeTab = 2;
            scrollAmount = 0;
            init();
        }, activeTab == 2));

        addDrawableChild(new DarkButton(x + WINDOW_WIDTH - 24, tabY, 24, 24, "✖", b -> {
            if (client != null) client.setScreen(null);
        }, false));

        RadarConfig cfg = RadarConfig.get();

        if (activeTab == 0) {
            int topY = y + 12;
            int searchW = 204;
            if (oldSearch != null) {
                searchField = oldSearch;
                searchField.setX(x + 10);
                searchField.setY(topY);
                searchField.setWidth(searchW);
                addSelectableChild(searchField);
            } else {
                searchField = new TextFieldWidget(textRenderer, x + 10, topY, searchW, 20, Text.literal("Поиск..."));
                searchField.setMaxLength(32);
                searchField.setText(searchQuery);
                searchField.setChangedListener(s -> {
                    searchQuery = s;
                    scrollAmount = 0;
                });
                addSelectableChild(searchField);
            }
            if (searchFocused) setFocused(searchField);

            DarkButton clearBtn = new DarkButton(x + 218, topY, 72, 20, "Очистить", b -> {
                RadarHistory.get().clear();
                scrollAmount = 0;
            }, false);
            addDrawableChild(clearBtn);

        } else if (activeTab == 1) {
            int topY = y + 12;
            addDrawableChild(new DarkButton(x + 218, topY, 72, 20, "Очистить", b -> {
                RadarMarkers.get().clear();
                scrollAmount = 0;
            }, false));

        } else {
            int pad = 20;
            int bw = WINDOW_WIDTH - 2 * pad;
            int cy = y + 16;
            int gap = 6;

            addDrawableChild(new DarkButton(x + pad, cy, bw, 20,
                    "Радар HUD: " + (cfg.enabled ? "ВКЛ" : "ВЫКЛ"), b -> {
                cfg.enabled = !cfg.enabled;
                cfg.save();
                init();
            }, cfg.enabled));
            cy += 20 + gap;

            addDrawableChild(new DarkButton(x + pad, cy, bw, 20,
                    "Звук (дзынь) при игроке: " + (cfg.soundAlert ? "ВКЛ" : "ВЫКЛ"), b -> {
                cfg.soundAlert = !cfg.soundAlert;
                cfg.save();
                init();
            }, cfg.soundAlert));
            cy += 20 + gap;

            addDrawableChild(new DarkButton(x + pad, cy, bw, 20,
                    "Чат-оповещения: " + (cfg.chatAlert ? "ВКЛ" : "ВЫКЛ"), b -> {
                cfg.chatAlert = !cfg.chatAlert;
                cfg.save();
                init();
            }, cfg.chatAlert));
            cy += 20 + gap;

            addDrawableChild(new DarkButton(x + pad, cy, bw, 20,
                    "Показывать невидимок: " + (cfg.showInvisible ? "ВКЛ" : "ВЫКЛ"), b -> {
                cfg.showInvisible = !cfg.showInvisible;
                cfg.save();
                init();
            }, cfg.showInvisible));
            cy += 20 + gap;

            addDrawableChild(new DarkButton(x + pad, cy, bw, 20,
                    "Размер HUD: " + Math.round(cfg.scale * 100) + "%", b -> {
                float[] steps = {0.6f, 0.75f, 0.85f, 1.0f, 1.15f, 1.3f, 1.5f, 1.75f, 2.0f};
                float next = steps[0];
                for (float st : steps) {
                    if (st > cfg.scale + 0.02f) { next = st; break; }
                }
                cfg.scale = next;
                cfg.save();
                init();
            }, false));
            cy += 20 + gap;

            addDrawableChild(new DarkButton(x + pad, cy, bw, 20,
                    "Редактировать позицию HUD", b -> {
                if (client != null) client.setScreen(new RadarEditScreen());
            }, false));
        }
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        super.renderBackground(context, mouseX, mouseY, delta);
        int x = (this.width - WINDOW_WIDTH) / 2;
        int y = (this.height - WINDOW_HEIGHT) / 2;

        context.fill(x, y, x + WINDOW_WIDTH, y + WINDOW_HEIGHT, 0xEE0F172A);
        int border = 0xFF334155;
        context.fill(x, y, x + WINDOW_WIDTH, y + 1, border);
        context.fill(x, y + WINDOW_HEIGHT - 1, x + WINDOW_WIDTH, y + WINDOW_HEIGHT, border);
        context.fill(x, y, x + 1, y + WINDOW_HEIGHT, border);
        context.fill(x + WINDOW_WIDTH - 1, y, x + WINDOW_WIDTH, y + WINDOW_HEIGHT, border);
    }

    @Override
    public void render(DrawContext context, int mx, int my, float delta) {
        super.render(context, mx, my, delta);
        if (activeTab == 2) return;

        int x = (this.width - WINDOW_WIDTH) / 2;
        int y = (this.height - WINDOW_HEIGHT) / 2;

        if (activeTab == 1) {
            renderMarkersTab(context, mx, my, x, y);
            return;
        }

        if (searchField != null) {
            searchField.render(context, mx, my, delta);
            if (searchField.getText().isEmpty() && !searchField.isFocused()) {
                context.drawText(textRenderer, Text.literal("Поиск по нику..."), searchField.getX() + 4, searchField.getY() + 6, 0xFF64748B, false);
            }
        }

        int listY = y + 38;
        int listH = WINDOW_HEIGHT - 48;
        List<RadarHistory.Record> list = RadarHistory.get().getRecent(100, searchQuery);
        int contentH = list.size() * ROW_H;
        int maxScroll = Math.max(0, contentH - listH);
        scrollAmount = MathHelper.clamp(scrollAmount, 0, maxScroll);

        context.enableScissor(x + 2, listY, x + WINDOW_WIDTH - 2, listY + listH);

        if (list.isEmpty()) {
            context.drawCenteredTextWithShadow(textRenderer, "История пуста — игроки появятся автоматически", x + WINDOW_WIDTH / 2, listY + 36, 0xFF64748B);
        } else {
            Matrix3x2fStack matrices = context.getMatrices();
            int startY = listY - (int) scrollAmount;
            for (int i = 0; i < list.size(); i++) {
                RadarHistory.Record r = list.get(i);
                int ry = startY + i * ROW_H;
                if (ry < listY - ROW_H || ry >= listY + listH) continue;

                boolean hovered = mx >= x + 8 && mx <= x + WINDOW_WIDTH - 10 && my >= ry && my < ry + ROW_H && my >= listY && my < listY + listH;
                boolean marked = RadarMarkers.get().hasMarkerAt(r.x, r.y, r.z, r.world);
                if (hovered) {
                    context.fill(x + 8, ry, x + WINDOW_WIDTH - 10, ry + ROW_H - 1, 0x3038BDF8);
                }

                String nameLine = (marked ? "◆ " : "") + r.name + (r.invisible ? " [INV]" : "");
                int nameCol = marked ? 0xFFFBBF24 : (r.invisible ? 0xFFC084FC : 0xFFE2E8F0);
                context.drawText(textRenderer, Text.literal(nameLine), x + 12, ry + 3, nameCol, false);

                String coords = r.x + " " + r.y + " " + r.z;
                int coordCol = hovered ? 0xFFFFFFFF : (r.y < 50 ? 0xFFFBBF24 : 0xFF4ADE80);
                int coordW = textRenderer.getWidth(coords);
                context.drawText(textRenderer, Text.literal(coords), x + WINDOW_WIDTH - 14 - coordW, ry + 3, coordCol, false);

                String sub = r.formattedTime() + " · " + r.shortWorld()
                        + (hovered ? (marked ? "  | ЛКМ: копия · ПКМ: убрать" : "  | ЛКМ: копия · ПКМ: маркер") : "");
                matrices.pushMatrix();
                matrices.translate(x + 12, ry + 14);
                matrices.scale(0.75f, 0.75f);
                context.drawText(textRenderer, Text.literal(sub), 0, 0, 0xFF94A3B8, false);
                matrices.popMatrix();

                context.fill(x + 10, ry + ROW_H - 1, x + WINDOW_WIDTH - 10, ry + ROW_H, 0x22FFFFFF);
            }
        }

        context.disableScissor();

        if (maxScroll > 0) {
            int barH = Math.max(20, (int) ((float) listH / contentH * listH));
            int barY = listY + (int) (scrollAmount / maxScroll * (listH - barH));
            int barX = x + WINDOW_WIDTH - 6;
            context.fill(barX, listY, barX + 4, listY + listH, 0x40000000);
            context.fill(barX, barY, barX + 4, barY + barH, 0xFF606060);
        }
    }

    private void renderMarkersTab(DrawContext context, int mx, int my, int x, int y) {
        List<RadarMarkers.Marker> list = RadarMarkers.get().getAll();
        context.drawText(textRenderer, Text.literal("Маркеры (" + list.size() + ") · ПКМ в Истории"), x + 12, y + 18, 0xFF94A3B8, false);

        int listY = y + 38;
        int listH = WINDOW_HEIGHT - 48;
        int contentH = list.size() * ROW_H;
        int maxScroll = Math.max(0, contentH - listH);
        scrollAmount = MathHelper.clamp(scrollAmount, 0, maxScroll);

        context.enableScissor(x + 2, listY, x + WINDOW_WIDTH - 2, listY + listH);

        if (list.isEmpty()) {
            context.drawCenteredTextWithShadow(textRenderer, "Нет маркеров — ПКМ по игроку в Истории", x + WINDOW_WIDTH / 2, listY + 36, 0xFF64748B);
        } else {
            Matrix3x2fStack matrices = context.getMatrices();
            String curWorld = (client != null && client.world != null) ? client.world.getRegistryKey().getValue().toString() : "";
            int startY = listY - (int) scrollAmount;
            for (int i = 0; i < list.size(); i++) {
                RadarMarkers.Marker m = list.get(i);
                int ry = startY + i * ROW_H;
                if (ry < listY - ROW_H || ry >= listY + listH) continue;

                boolean hovered = mx >= x + 8 && mx <= x + WINDOW_WIDTH - 10 && my >= ry && my < ry + ROW_H && my >= listY && my < listY + listH;
                if (hovered) {
                    context.fill(x + 8, ry, x + WINDOW_WIDTH - 10, ry + ROW_H - 1, 0x3038BDF8);
                }

                int col = m.visible ? ((m.color & 0x00FFFFFF) | 0xFF000000) : 0xFF64748B;
                context.fill(x + 12, ry + 5, x + 16, ry + 9, col);
                context.drawText(textRenderer, Text.literal(m.name), x + 20, ry + 3, m.visible ? 0xFFFFFFFF : 0xFF64748B, false);

                String coords = m.x + " " + m.y + " " + m.z;
                String distStr = "";
                if (client != null && client.player != null && curWorld.equals(m.world)) {
                    int d = (int) Math.round(Math.hypot(Math.hypot(client.player.getX() - m.x, client.player.getY() - m.y), client.player.getZ() - m.z));
                    distStr = " (" + d + "м)";
                }
                String sub = m.shortWorld() + " · " + coords + distStr;
                matrices.pushMatrix();
                matrices.translate(x + 20, ry + 14);
                matrices.scale(0.75f, 0.75f);
                context.drawText(textRenderer, Text.literal(sub), 0, 0, 0xFF94A3B8, false);
                matrices.popMatrix();

                // Toggle eye + delete buttons on the right
                int delX = x + WINDOW_WIDTH - 24;
                int eyeX = delX - 20;
                boolean eyeHov = mx >= eyeX && mx <= eyeX + 16 && my >= ry + 4 && my <= ry + 20;
                boolean delHov = mx >= delX && mx <= delX + 16 && my >= ry + 4 && my <= ry + 20;
                context.fill(eyeX, ry + 4, eyeX + 16, ry + 20, eyeHov ? 0xFF334155 : 0xFF1E293B);
                context.drawCenteredTextWithShadow(textRenderer, m.visible ? "●" : "○", eyeX + 8, ry + 8, m.visible ? 0xFF4ADE80 : 0xFF64748B);
                context.fill(delX, ry + 4, delX + 16, ry + 20, delHov ? 0xFF7F1D1D : 0xFF1E293B);
                context.drawCenteredTextWithShadow(textRenderer, "✖", delX + 8, ry + 8, delHov ? 0xFFFFFFFF : 0xFFF87171);

                context.fill(x + 10, ry + ROW_H - 1, x + WINDOW_WIDTH - 10, ry + ROW_H, 0x22FFFFFF);
            }
        }

        context.disableScissor();

        if (maxScroll > 0) {
            int barH = Math.max(20, (int) ((float) listH / contentH * listH));
            int barY = listY + (int) (scrollAmount / maxScroll * (listH - barH));
            int barX = x + WINDOW_WIDTH - 6;
            context.fill(barX, listY, barX + 4, listY + listH, 0x40000000);
            context.fill(barX, barY, barX + 4, barY + barH, 0xFF606060);
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (activeTab == 0 || activeTab == 1) {
            int listH = WINDOW_HEIGHT - 48;
            int size = (activeTab == 0) ? RadarHistory.get().getRecent(100, searchQuery).size() : RadarMarkers.get().getAll().size();
            int contentH = size * ROW_H;
            int maxScroll = Math.max(0, contentH - listH);
            scrollAmount = MathHelper.clamp(scrollAmount - (float) verticalAmount * 18, 0, maxScroll);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        int x = (this.width - WINDOW_WIDTH) / 2;
        int y = (this.height - WINDOW_HEIGHT) / 2;
        int listY = y + 38;
        int listH = WINDOW_HEIGHT - 48;

        if (activeTab == 0) {
            if (click.button() == 0 && searchField != null && searchField.mouseClicked(click, doubled)) {
                setFocused(searchField);
                return true;
            }
            if (click.x() >= x + 8 && click.x() <= x + WINDOW_WIDTH - 10 && click.y() >= listY && click.y() <= listY + listH) {
                List<RadarHistory.Record> list = RadarHistory.get().getRecent(100, searchQuery);
                int idx = (int) ((click.y() - listY + scrollAmount) / ROW_H);
                if (idx >= 0 && idx < list.size()) {
                    RadarHistory.Record r = list.get(idx);
                    String coords = r.x + " " + r.y + " " + r.z;
                    if (click.button() == 0) {
                        if (client != null) {
                            client.keyboard.setClipboard(coords);
                            if (client.player != null) {
                                client.player.sendMessage(Text.literal("§b[Radar] §aСкопировано: §e" + coords + " §7(" + r.name + ")"), false);
                            }
                        }
                        return true;
                    } else if (click.button() == 1) {
                        int col = r.invisible ? 0xC084FC : (r.y < 50 ? 0xFBBF24 : 0x38BDF8);
                        boolean added = RadarMarkers.get().toggleAt(r.name, r.x, r.y, r.z, r.world, col);
                        if (client != null && client.player != null) {
                            client.player.playSound(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 0.5f, added ? 1.4f : 0.8f);
                            client.player.sendMessage(Text.literal(added
                                    ? "§b[Radar] §aМаркер создан: §f" + r.name + " §e[" + coords + "]"
                                    : "§b[Radar] §cМаркер удалён: §f" + r.name + " §7[" + coords + "]"), false);
                        }
                        return true;
                    }
                }
            }
        } else if (activeTab == 1 && click.button() == 0) {
            if (click.x() >= x + 8 && click.x() <= x + WINDOW_WIDTH - 10 && click.y() >= listY && click.y() <= listY + listH) {
                List<RadarMarkers.Marker> list = RadarMarkers.get().getAll();
                int idx = (int) ((click.y() - listY + scrollAmount) / ROW_H);
                if (idx >= 0 && idx < list.size()) {
                    RadarMarkers.Marker m = list.get(idx);
                    int delX = x + WINDOW_WIDTH - 24;
                    int eyeX = delX - 20;
                    if (click.x() >= delX && click.x() <= delX + 16) {
                        RadarMarkers.get().remove(idx);
                        return true;
                    }
                    if (click.x() >= eyeX && click.x() <= eyeX + 16) {
                        RadarMarkers.get().toggleVisible(idx);
                        return true;
                    }
                    String coords = m.x + " " + m.y + " " + m.z;
                    if (client != null) {
                        client.keyboard.setClipboard(coords);
                        if (client.player != null) {
                            client.player.sendMessage(Text.literal("§b[Radar] §aСкопировано: §e" + coords + " §7(" + m.name + ")"), false);
                        }
                    }
                    return true;
                }
            }
        }
        return super.mouseClicked(click, doubled);
    }
}
