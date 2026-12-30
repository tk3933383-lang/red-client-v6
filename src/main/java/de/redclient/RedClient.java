package de.redclient;

import de.redclient.mixin.OverlayAccessor;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.util.Identifier;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import org.lwjgl.glfw.GLFW;
import java.util.*;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import net.minecraft.item.Items;

public class RedClient implements ClientModInitializer {
    public static Config config;
    public static KeyBinding zoom;
    private static KeyBinding menu;
    public static final Deque<Long> clicks = new ArrayDeque<>();

    private static final KeyBinding.Category CATEGORY =
            KeyBinding.Category.create(Identifier.of("redclient", "main"));

    private static KeyBinding key(String name, InputUtil.Type type, int code) {
        return KeyBindingHelper.registerKeyBinding(
                new KeyBinding("key.redclient." + name, type, code, CATEGORY));
    }

    @Override
    public void onInitializeClient() {
        config = Config.load();
        menu = key("menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_6);
        zoom = key("zoom", InputUtil.Type.MOUSE, GLFW.GLFW_MOUSE_BUTTON_5);

        ClientLifecycleEvents.CLIENT_STARTED.register(c -> applyHitColor());

        ClientTickEvents.END_CLIENT_TICK.register(c -> {
            while (menu.wasPressed()) c.setScreen(new MenuScreen());
        });

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) ->
            dispatcher.register(ClientCommandManager.literal("fpsboost").executes(ctx -> {
                config.noParticles = !config.noParticles;
                config.save();
                ctx.getSource().sendFeedback(Text.literal("FPS Boost: " + (config.noParticles ? "AN" : "AUS")));
                return 1;
            })));

        WorldFx.register();

        // HUD wird über mixin/HudMixin gezeichnet
    }

    private static final long START = System.currentTimeMillis();

    public static void drawHud(DrawContext ctx) {
        MinecraftClient c = MinecraftClient.getInstance();
        if (c.player == null || c.options.hudHidden) return;
        long now = System.currentTimeMillis();
        while (!clicks.isEmpty() && now - clicks.peekFirst() > 1000) clicks.pollFirst();
        int w = ctx.getScaledWindowWidth(), h = ctx.getScaledWindowHeight();
        if (config.get("cos.fist", 0) == 1 && c.options.getPerspective().isFirstPerson()) {
            float swing = c.player.getHandSwingProgress(c.getRenderTickCounter().getTickProgress(false));
            int punch = (int) (Math.sin(swing * Math.PI) * 45);
            glove(ctx, w / 2 + 110 - punch, h - 62 - punch / 2, false);
            glove(ctx, w / 2 - 160, h - 62, true);
        }

        List<String[]> lines = new ArrayList<>();
        if (config.on("fps")) lines.add(new String[]{"fps", "FPS: " + c.getCurrentFps()});
        if (config.on("ping") && c.getNetworkHandler() != null) {
            var entry = c.getNetworkHandler().getPlayerListEntry(c.player.getUuid());
            if (entry != null) lines.add(new String[]{"ping", "Ping: " + entry.getLatency() + " ms"});
        }
        if (config.on("cps")) lines.add(new String[]{"cps", "CPS: " + clicks.size()});
        if (config.on("coords")) lines.add(new String[]{"coords", "XYZ: " + c.player.getBlockPos().toShortString()});
        if (config.on("clock")) {
            long min = (now - START) / 60000;
            lines.add(new String[]{"clock", LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")) + " | " + min + " min"});
        }
        if (config.on("ram")) {
            Runtime r = Runtime.getRuntime();
            lines.add(new String[]{"ram", "RAM: " + (r.totalMemory() - r.freeMemory()) / 1048576 + " / " + r.maxMemory() / 1048576 + " MB"});
        }
        if (config.on("totems")) lines.add(new String[]{"totems", "Totems: " + c.player.getInventory().count(Items.TOTEM_OF_UNDYING)});
        if (config.on("dir")) lines.add(new String[]{"dir", "Richtung: " + c.player.getHorizontalFacing().asString()});
        if (config.on("speed")) lines.add(new String[]{"speed",
                String.format("Tempo: %.1f b/s", c.player.getVelocity().horizontalLength() * 20)});
        if (config.on("spotify")) {
            String song = Spotify.current();
            if (!song.isEmpty()) lines.add(new String[]{"spotify", "♫ " + c.textRenderer.trimToWidth(song, 180)});
        }
        if (config.on("potions")) for (var e : c.player.getStatusEffects()) {
            String time = e.isInfinite() ? "∞" : String.format("%d:%02d", e.getDuration() / 1200, e.getDuration() / 20 % 60);
            lines.add(new String[]{"potions", e.getEffectType().value().getName().getString() + " " + (e.getAmplifier() + 1) + " - " + time});
        }
        int[] used = new int[9]; // belegte Höhe je Ecke
        for (String[] line : lines) {
            int[] p = place(used, line[0], 0, 0, c.textRenderer.getWidth(line[1]) + 4, 13, w, h);
            box(ctx, c, line[1], p[0] + 2, p[1] + 2, WorldFx.argb(line[0]));
        }

        if (config.on("armor")) {
            List<net.minecraft.item.ItemStack> worn = new ArrayList<>();
            for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST,
                    EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                var stack = c.player.getEquippedStack(slot);
                if (!stack.isEmpty()) worn.add(stack);
            }
            if (!worn.isEmpty()) {
                int[] p = place(used, "armor", 2, 2, 48, worn.size() * 18, w, h);
                int ay = p[1];
                for (var stack : worn) {
                    ctx.drawItem(stack, p[0] + 30, ay);
                    if (stack.isDamageable())
                        box(ctx, c, "" + (stack.getMaxDamage() - stack.getDamage()), p[0] + 2, ay + 4, WorldFx.argb("armor"));
                    ay += 18;
                }
            }
        }
        if (config.on("keys")) {
            var o = c.options;
            int[] p = place(used, "keys", 2, 0, 58, 62, w, h);
            int x = p[0], ky = p[1];
            cap(ctx, c, "W", x + 20, ky, 18, o.forwardKey.isPressed());
            cap(ctx, c, "A", x, ky + 20, 18, o.leftKey.isPressed());
            cap(ctx, c, "S", x + 20, ky + 20, 18, o.backKey.isPressed());
            cap(ctx, c, "D", x + 40, ky + 20, 18, o.rightKey.isPressed());
            cap(ctx, c, "LMB", x, ky + 40, 28, o.attackKey.isPressed());
            cap(ctx, c, "RMB", x + 30, ky + 40, 28, o.useKey.isPressed());
        }
        if (config.on("crosshair") && c.options.getPerspective().isFirstPerson()) {
            int n = config.get("crosshair.size", 4), color = WorldFx.argb("crosshair");
            ctx.fill(w / 2 - n - 1, h / 2, w / 2 + n, h / 2 + 1, color);
            ctx.fill(w / 2 - 1, h / 2 - n, w / 2, h / 2 + n + 1, color);
        }
    }

    // Seite: 0 links, 1 Mitte, 2 rechts. Höhe: 0 oben, 1 Mitte, 2 unten.
    private static int[] place(int[] used, String id, int side, int height, int bw, int bh, int w, int h) {
        side = config.get(id + ".side", side);
        height = config.get(id + ".height", height);
        int slot = height * 3 + side;
        int x = side == 0 ? 4 : side == 1 ? (w - bw) / 2 : w - bw - 4;
        int y = height == 0 ? 3 + used[slot] : height == 1 ? h / 2 + 14 + used[slot] : h - 60 - used[slot] - bh;
        used[slot] += bh;
        // nie außerhalb des Bildschirms
        x = Math.max(0, Math.min(x, w - bw));
        y = Math.max(0, Math.min(y, h - bh));
        return new int[]{x, y};
    }

    public static int nameColor(int i) {
        float[] k = WorldFx.RGB[i];
        return (int) (k[0] * 255) << 16 | (int) (k[1] * 255) << 8 | (int) (k[2] * 255);
    }

    private static void glove(DrawContext ctx, int x, int y, boolean left) {
        int main = 0xFF000000 | nameColor(config.get("cos.color", 0));
        int thumb = left ? x + 40 : x - 10;
        ctx.fill(x + 6, y, x + 44, y + 4, main);
        ctx.fill(x + 2, y + 4, x + 48, y + 8, main);
        ctx.fill(x, y + 8, x + 50, y + 36, main);
        ctx.fill(x + 4, y + 36, x + 46, y + 42, main);
        ctx.fill(thumb, y + 18, thumb + 20, y + 34, main);
        ctx.fill(x + 8, y + 6, x + 20, y + 12, 0x60FFFFFF);
        ctx.fill(x + 9, y + 42, x + 41, y + 62, 0xFFEEEEEE);
        ctx.fill(x + 9, y + 47, x + 41, y + 51, main);
    }

    private static void box(DrawContext ctx, MinecraftClient c, String text, int x, int y, int color) {
        ctx.fill(x - 2, y - 2, x + 2 + c.textRenderer.getWidth(text), y + 10, 0x90000000);
        ctx.drawTextWithShadow(c.textRenderer, text, x, y, color);
    }

    private static void cap(DrawContext ctx, MinecraftClient c, String text, int x, int y, int w, boolean down) {
        ctx.fill(x, y, x + w, y + 18, down ? WorldFx.argb("keys") : 0x90000000);
        ctx.drawCenteredTextWithShadow(c.textRenderer, text, x + w / 2, y + 5, 0xFFFFFFFF);
    }

    public static void applyHitColor() {
        var overlay = MinecraftClient.getInstance().gameRenderer.getOverlayTexture();
        NativeImageBackedTexture tex = ((OverlayAccessor) overlay).redclient$getTexture();
        NativeImage img = tex.getImage();
        if (img == null) return;
        // kleineres Alpha = kräftigeres Rot
        int color = 0xB2FF0000;
        if (config.on("hit")) {
            int[] alpha = {0x99, 0x66, 0x33};
            int a = alpha[Math.floorMod(config.get("hit.power", 2) - 1, 3)];
            color = a << 24 | (WorldFx.argb("hit") & 0xFFFFFF);
        }
        for (int y = 0; y < 8; y++)
            for (int x = 0; x < 16; x++) img.setColorArgb(x, y, color);
        tex.upload();
    }
}
