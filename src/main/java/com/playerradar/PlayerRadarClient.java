package com.playerradar;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.text.TextColor;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

import java.util.List;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

public class PlayerRadarClient implements ClientModInitializer {

    public static final KeyBinding.Category KEY_CATEGORY = KeyBinding.Category.create(Identifier.of("playerradar", "main"));
    public static KeyBinding keyMenu;
    public static KeyBinding keyToggle;
    public static KeyBinding keyEdit;

    @Override
    public void onInitializeClient() {
        RadarConfig.get();

        // If AucHelper Pro is NOT installed, bind Radar Menu to Left Alt by default;
        // if AucHelper Pro IS installed, Radar is accessible via its Left Alt tab (and user can still set a separate key here).
        int defaultMenuKey = FabricLoader.getInstance().isModLoaded("auchelper")
                ? GLFW.GLFW_KEY_UNKNOWN : GLFW.GLFW_KEY_LEFT_ALT;
        keyMenu = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.playerradar.menu", InputUtil.Type.KEYSYM, defaultMenuKey, KEY_CATEGORY));
        keyToggle = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.playerradar.toggle", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, KEY_CATEGORY));
        keyEdit = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.playerradar.edit", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, KEY_CATEGORY));

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> RadarCore.get().reset());

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            dispatcher.register(literal("radar")
                .executes(ctx -> {
                    toggleRadar(MinecraftClient.getInstance());
                    return 1;
                })
                .then(literal("toggle").executes(ctx -> {
                    toggleRadar(MinecraftClient.getInstance());
                    return 1;
                }))
                .then(literal("chat").executes(ctx -> {
                    RadarConfig cfg = RadarConfig.get();
                    cfg.chatAlert = !cfg.chatAlert;
                    cfg.save();
                    MinecraftClient client = MinecraftClient.getInstance();
                    if (client.player != null) {
                        client.player.sendMessage(Text.literal("§b[Radar] §fЧат-оповещения: " + (cfg.chatAlert ? "§aВКЛ" : "§cВЫКЛ")), false);
                    }
                    return 1;
                }))
                .then(literal("invis").executes(ctx -> {
                    RadarConfig cfg = RadarConfig.get();
                    cfg.showInvisible = !cfg.showInvisible;
                    cfg.save();
                    MinecraftClient client = MinecraftClient.getInstance();
                    if (client.player != null) {
                        client.player.sendMessage(Text.literal("§b[Radar] §fНевидимки: " + (cfg.showInvisible ? "§aВКЛ" : "§cВЫКЛ")), false);
                    }
                    return 1;
                }))
                .then(literal("edit").executes(ctx -> {
                    MinecraftClient client = MinecraftClient.getInstance();
                    client.execute(() -> client.setScreen(new RadarEditScreen()));
                    return 1;
                }))
                .then(literal("menu").executes(ctx -> {
                    MinecraftClient client = MinecraftClient.getInstance();
                    client.execute(() -> client.setScreen(new RadarMenuScreen(null)));
                    return 1;
                }))
                .then(literal("history")
                    .executes(ctx -> {
                        printHistory(MinecraftClient.getInstance(), null);
                        return 1;
                    })
                    .then(argument("filter", StringArgumentType.greedyString()).executes(ctx -> {
                        printHistory(MinecraftClient.getInstance(), StringArgumentType.getString(ctx, "filter"));
                        return 1;
                    }))
                )
                .then(literal("h")
                    .executes(ctx -> {
                        printHistory(MinecraftClient.getInstance(), null);
                        return 1;
                    })
                    .then(argument("filter", StringArgumentType.greedyString()).executes(ctx -> {
                        printHistory(MinecraftClient.getInstance(), StringArgumentType.getString(ctx, "filter"));
                        return 1;
                    }))
                )
                .then(literal("clear").executes(ctx -> {
                    RadarHistory.get().clear();
                    MinecraftClient client = MinecraftClient.getInstance();
                    if (client.player != null) {
                        client.player.sendMessage(Text.literal("§b[Radar] §fИстория очищена."), false);
                    }
                    return 1;
                }))
                .then(literal("mark")
                    .then(argument("name", StringArgumentType.word())
                        .then(argument("x", IntegerArgumentType.integer())
                            .then(argument("y", IntegerArgumentType.integer())
                                .then(argument("z", IntegerArgumentType.integer()).executes(ctx -> {
                                    String name = StringArgumentType.getString(ctx, "name");
                                    int mx = IntegerArgumentType.getInteger(ctx, "x");
                                    int my = IntegerArgumentType.getInteger(ctx, "y");
                                    int mz = IntegerArgumentType.getInteger(ctx, "z");
                                    MinecraftClient client = MinecraftClient.getInstance();
                                    String world = (client.world != null) ? client.world.getRegistryKey().getValue().toString() : "minecraft:overworld";
                                    int col = my < 50 ? 0xFBBF24 : 0x38BDF8;
                                    RadarMarkers.get().addOrUpdate(name, mx, my, mz, world, col);
                                    if (client.player != null) {
                                        client.player.sendMessage(Text.literal("§b[Radar] §aМаркер создан: §f" + name + " §e[" + mx + " " + my + " " + mz + "]"), false);
                                    }
                                    return 1;
                                }))
                            )
                        )
                    )
                )
                .then(literal("unmark").executes(ctx -> {
                    RadarMarkers.get().clear();
                    MinecraftClient client = MinecraftClient.getInstance();
                    if (client.player != null) {
                        client.player.sendMessage(Text.literal("§b[Radar] §fВсе маркеры удалены."), false);
                    }
                    return 1;
                }))
            );
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            RadarCore.get().onClientTick(client);

            while (keyMenu.wasPressed()) {
                if (client.currentScreen == null) {
                    client.setScreen(new RadarMenuScreen(null));
                } else if (client.currentScreen instanceof RadarMenuScreen) {
                    client.setScreen(null);
                }
            }
            while (keyToggle.wasPressed()) {
                toggleRadar(client);
            }
            while (keyEdit.wasPressed()) {
                if (client.currentScreen == null) {
                    client.setScreen(new RadarEditScreen());
                } else if (client.currentScreen instanceof RadarEditScreen) {
                    client.setScreen(null);
                }
            }
        });

        HudElementRegistry.addLast(Identifier.of("playerradar", "hud"), (drawContext, tickCounter) -> {
            MinecraftClient client = MinecraftClient.getInstance();
            RadarMarkers.get().renderWorldMarkers(drawContext, client);
            if (!(client.currentScreen instanceof RadarEditScreen)) {
                RadarCore.get().renderHud(drawContext, false);
            }
        });
    }

    private static void toggleRadar(MinecraftClient client) {
        RadarConfig cfg = RadarConfig.get();
        cfg.enabled = !cfg.enabled;
        cfg.save();
        if (client.player != null) {
            client.player.sendMessage(Text.literal("§b[Radar] §fРадар игроков: " + (cfg.enabled ? "§aВКЛ" : "§cВЫКЛ")), false);
        }
    }

    private static void printHistory(MinecraftClient client, String filter) {
        if (client.player == null) return;
        List<RadarHistory.Record> list = RadarHistory.get().getRecent(15, filter);
        if (list.isEmpty()) {
            client.player.sendMessage(Text.literal("§b[Radar] §7История пуста" + (filter != null ? " для «" + filter + "»" : "") + "."), false);
            return;
        }
        client.player.sendMessage(Text.literal("§b[Radar] §fПоследние игроки (" + list.size() + "/" + RadarHistory.get().size() + "):"), false);
        for (RadarHistory.Record r : list) {
            String coords = r.x + " " + r.y + " " + r.z;
            MutableText line = Text.literal("§8[" + r.formattedTime() + " " + r.shortWorld() + "] ")
                    .append(Text.literal(r.name + (r.invisible ? " [INV] " : " "))
                            .setStyle(Style.EMPTY.withColor(TextColor.fromRgb(r.invisible ? 0xC084FC : 0xFFFFFF))))
                    .append(Text.literal("[" + coords + "]")
                            .setStyle(Style.EMPTY
                                    .withColor(TextColor.fromRgb(r.y < 50 ? 0xFBBF24 : 0x4ADE80))
                                    .withBold(true)
                                    .withClickEvent(new ClickEvent.CopyToClipboard(coords))
                                    .withHoverEvent(new HoverEvent.ShowText(Text.literal("Клик — скопировать: " + coords)))))
                    .append(Text.literal(" [+Метка]")
                            .setStyle(Style.EMPTY
                                    .withColor(TextColor.fromRgb(0x38BDF8))
                                    .withClickEvent(new ClickEvent.RunCommand("/radar mark " + r.name + " " + r.x + " " + r.y + " " + r.z))
                                    .withHoverEvent(new HoverEvent.ShowText(Text.literal("Поставить 3D-маркер на " + coords)))));
            client.player.sendMessage(line, false);
        }
    }
}
