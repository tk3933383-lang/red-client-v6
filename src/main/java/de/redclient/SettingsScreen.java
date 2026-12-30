package de.redclient;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import java.util.*;

public class SettingsScreen extends Screen {
    private record Option(String key, String label, int def, int min, int max, int step) {}

    private final Screen parent;
    private final String id;
    private final List<Option> options = new ArrayList<>();

    public SettingsScreen(Screen parent, String id, String title) {
        super(Text.literal(title));
        this.parent = parent;
        this.id = id;
        if (!id.equals("zoom")) add("color", "Farbe", 0, 0, WorldFx.NAMES.length - 1, 1);
        if (List.of("fps", "ping", "clock", "coords", "keys", "cps", "ram", "potions", "armor", "totems", "dir", "speed", "spotify").contains(id)) {
            int side = id.equals("keys") || id.equals("armor") ? 2 : 0;
            add("side", "Seite", side, 0, 2, 1);
            add("height", "Höhe", id.equals("armor") ? 2 : 0, 0, 2, 1);
        }
        switch (id) {
            case "zoom" -> add("power", "Zoom-Stärke", 4, 2, 10, 1);
            case "hit" -> add("power", "Stärke", 2, 1, 3, 1);
            case "crosshair" -> add("size", "Größe", 4, 2, 12, 1);
            case "trail" -> add("time", "Dauer (Sek.)", 2, 1, 6, 1);
            case "jump" -> add("size", "Größe", 2, 1, 5, 1);
            case "kill" -> add("height", "Höhe", 20, 5, 40, 5);
        }
    }

    private void add(String name, String label, int def, int min, int max, int step) {
        options.add(new Option(id + "." + name, label, def, min, max, step));
    }

    private int left() { return width / 2 - 100; }
    private int top() { return height / 2 - 70; }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        super.render(ctx, mx, my, delta);
        var cfg = RedClient.config;
        int x = left(), y = top();
        ctx.fill(x - 8, y - 8, x + 208, y + 62 + options.size() * 22, 0xF0180A0C);
        ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, y, 0xFFFF3B3B);
        for (int i = 0; i <= options.size(); i++) {
            int ry = y + 18 + i * 22;
            if (i == options.size()) {
                boolean hover = mx >= x && mx < x + 200 && my >= ry && my < ry + 20;
                ctx.fill(x, ry, x + 200, ry + 20, hover ? 0xFFE02828 : 0xFF3A1C20);
                ctx.drawCenteredTextWithShadow(textRenderer, "Zurück", width / 2, ry + 6, 0xFFFFFFFF);
                continue;
            }
            Option o = options.get(i);
            int value = cfg.get(o.key(), o.def());
            ctx.drawTextWithShadow(textRenderer, o.label(), x, ry + 6, 0xFFFFFFFF);
            if (o.key().endsWith(".color")) {
                for (int d = 0; d <= o.max(); d++) {
                    int cx = x + 58 + d * 15;
                    if (d == value) MenuScreen.circle(ctx, cx, ry + 10, 7, 0xFFFFFFFF);
                    MenuScreen.circle(ctx, cx, ry + 10, 5, 0xFF000000 | RedClient.nameColor(d));
                }
                continue;
            }
            int knob = x + 80 + (value - o.min()) * 80 / (o.max() - o.min());
            ctx.fill(x + 80, ry + 9, x + 160, ry + 11, 0xFF444048);
            ctx.fill(x + 80, ry + 9, knob, ry + 11, 0xFFE02828);
            MenuScreen.circle(ctx, knob, ry + 10, 5, 0xFFFFFFFF);
            String shown = String.valueOf(value);
            if (o.key().endsWith(".side")) shown = new String[]{"Links", "Mitte", "Rechts"}[value];
            if (!id.equals("kill") && o.key().endsWith(".height")) shown = new String[]{"Oben", "Mitte", "Unten"}[value];
            ctx.drawTextWithShadow(textRenderer, shown, x + 170, ry + 6, 0xFFAAAAAA);
        }
        ctx.drawCenteredTextWithShadow(textRenderer, "Anklicken zum Einstellen",
                width / 2, y + 44 + options.size() * 22, 0xFFAAAAAA);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mx = click.x(), my = click.y();
        int button = click.button(), x = left(), y = top() + 18;
        if (button > 1 || mx < x || mx >= x + 200 || my < y) return super.mouseClicked(click, doubled);
        int i = (int) ((my - y) / 22);
        if (i == options.size()) { close(); return true; }
        if (i > options.size()) return super.mouseClicked(click, doubled);
        Option o = options.get(i);
        var cfg = RedClient.config;
        int value;
        if (o.key().endsWith(".color")) {
            value = (int) Math.floor((mx - (x + 51)) / 15);
            if (value < 0 || value > o.max()) return true;
        } else {
            double t = Math.max(0, Math.min(1, (mx - (x + 80)) / 80));
            value = o.min() + (int) Math.round(t * (o.max() - o.min()) / o.step()) * o.step();
        }
        cfg.values.put(o.key(), value);
        if (id.equals("hit")) RedClient.applyHitColor();
        cfg.save();
        return true;
    }

    @Override
    public void close() { client.setScreen(parent); }

    @Override
    public boolean shouldPause() { return false; }
}
