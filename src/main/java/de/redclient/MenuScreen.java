package de.redclient;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

public class MenuScreen extends Screen {
    private static final String[] TABS = {"HUD", "Kampf", "Hitbox", "Cosmetics", "Extras", "Packs", "Drops", "Crystals"};
    // {id, Titel}
    private static final String[][][] CARDS = {
        {{"fps", "FPS"}, {"ping", "Ping"}, {"clock", "Uhr"}, {"coords", "Koordinaten"}, {"keys", "Keystrokes"},
         {"cps", "CPS"}, {"ram", "RAM"}, {"potions", "Tränke"}, {"armor", "Rüstung"}, {"totems", "Totems"},
         {"dir", "Richtung"}, {"speed", "Tempo"}, {"spotify", "Spotify"}},
        {{"hit", "Hit-Effekt"}, {"kill", "Kill-Effekt"}},
        {{"hitbox", "Hitbox"}, {"hitboxColor", "Hitbox-Farbe"}},
        {},
        {{"jump", "Sprung-Kreis"}, {"trail", "Lauf-Spur"}, {"crosshair", "Crosshair"}, {"zoom", "Zoom"}},
        {},
        {},
        {}
    };
    private static final String[] ROWS = {"Rücken", "Kopf", "Aura", "Farbe", "Nametag", "Verlauf", "Fäuste"};
    private static final String[] KEYS = {"cos.back", "cos.head", "cos.aura", "cos.color", "cos.name", "cos.color2", "cos.fist"};
    private static int tab = 0;
    private static String query = "";

    // Ohne Suchtext: Kacheln des Tabs. Sonst: Treffer aus allen Tabs.
    private String[][] cards() {
        if (query.isBlank()) return CARDS[tab];
        return java.util.Arrays.stream(CARDS).flatMap(java.util.Arrays::stream)
                .filter(c -> c[1].toLowerCase().contains(query.trim().toLowerCase()))
                .limit(12).toArray(String[][]::new);
    }

    public MenuScreen() { super(Text.literal("RedClient")); }

    private TextFieldWidget nick, friends, searchField;

    @Override
    protected void init() {
        nick = null;
        friends = null;
        var search = new TextFieldWidget(textRenderer, left() + 270, top() + 5, 112, 16, Text.literal("Suche"));
        search.setPlaceholder(Text.literal("Suchen..."));
        search.setText(query);
        search.setChangedListener(value -> query = value);
        addDrawableChild(search);
        searchField = search;
        if (tab == 5) loadPacks();
        if (tab != 4) return;
        nick = new TextFieldWidget(textRenderer, left() + 190, top() + 98, 190, 18, Text.literal("Nick"));
        nick.setMaxLength(16);
        nick.setText(RedClient.config.nick);
        nick.setChangedListener(value -> {
            RedClient.config.nick = value;
            RedClient.config.save();
        });
        addSelectableChild(nick);
        friends = new TextFieldWidget(textRenderer, left() + 190, top() + 152, 190, 18, Text.literal("Freunde"));
        friends.setMaxLength(200);
        friends.setText(RedClient.config.friends);
        friends.setChangedListener(value -> {
            RedClient.config.friends = value;
            RedClient.config.save();
        });
        addSelectableChild(friends);
    }

    private static final int PER_PAGE = 6;
    private final java.util.List<net.minecraft.resource.ResourcePackProfile> packs = new java.util.ArrayList<>();
    private final java.util.Set<String> chosen = new java.util.LinkedHashSet<>();
    private int page = 0;

    private void loadPacks() {
        var manager = client.getResourcePackManager();
        manager.scanPacks();
        packs.clear();
        chosen.clear();
        for (var profile : manager.getProfiles()) if (!profile.isRequired()) packs.add(profile);
        chosen.addAll(manager.getEnabledIds());
        page = 0;
    }

    private void applyPacks() {
        var manager = client.getResourcePackManager();
        for (var profile : packs) {
            if (chosen.contains(profile.getId())) manager.enable(profile.getId());
            else manager.disable(profile.getId());
        }
        var options = client.options;
        client.setScreen(null);
        options.refreshResourcePacks(manager); // speichert die Auswahl und lädt neu
    }

    private int pages() { return Math.max(1, (packs.size() + PER_PAGE - 1) / PER_PAGE); }

    private void renderPacks(DrawContext ctx, int x, int y) {
        if (packs.isEmpty())
            ctx.drawTextWithShadow(textRenderer, "Keine Packs im Ordner resourcepacks.", x + 94, y + 34, 0xFF999999);
        for (int i = 0; i < PER_PAGE && page * PER_PAGE + i < packs.size(); i++) {
            var profile = packs.get(page * PER_PAGE + i);
            boolean on = chosen.contains(profile.getId());
            int ry = y + 28 + i * 27;
            ctx.fill(x + 94, ry, x + 382, ry + 24, 0xFF261214);
            String name = textRenderer.trimToWidth(profile.getDisplayName().getString(), 236);
            ctx.drawTextWithShadow(textRenderer, name, x + 102, ry + 8, 0xFFFFFFFF);
            ctx.fill(x + 354, ry + 7, x + 374, ry + 17, on ? 0xFFE02828 : 0xFF444048);
            int knob = x + (on ? 365 : 355);
            ctx.fill(knob, ry + 8, knob + 8, ry + 16, 0xFFFFFFFF);
        }
        String[] labels = {"<", ">", "Packs laden"};
        int[][] spans = {{94, 114}, {166, 186}, {290, 382}};
        for (int i = 0; i < 3; i++) {
            ctx.fill(x + spans[i][0], y + 200, x + spans[i][1], y + 220, 0xFFE02828);
            ctx.drawCenteredTextWithShadow(textRenderer, labels[i], x + (spans[i][0] + spans[i][1]) / 2, y + 206, 0xFFFFFFFF);
        }
        ctx.drawCenteredTextWithShadow(textRenderer, (page + 1) + "/" + pages(), x + 140, y + 206, 0xFFFFFFFF);
    }

    private boolean clickPacks(double mx, double my, int x, int y) {
        if (my >= y + 200 && my < y + 220) {
            if (mx >= x + 94 && mx < x + 114) page = Math.floorMod(page - 1, pages());
            else if (mx >= x + 166 && mx < x + 186) page = Math.floorMod(page + 1, pages());
            else if (mx >= x + 290 && mx < x + 382) applyPacks();
            return true;
        }
        if (mx < x + 94 || mx >= x + 382 || my < y + 28 || my >= y + 28 + PER_PAGE * 27) return false;
        int i = page * PER_PAGE + (int) ((my - y - 28) / 27);
        if (i >= packs.size()) return false;
        String id = packs.get(i).getId();
        if (!chosen.remove(id)) chosen.add(id);
        return true;
    }

    // Drops: ohne Suchtext erst deine Auswahl, dann typische PvP-Items
    private java.util.List<net.minecraft.item.Item> drops() {
        var cfg = RedClient.config;
        var result = new java.util.LinkedHashSet<net.minecraft.item.Item>();
        String q = query.trim().toLowerCase();
        if (q.isEmpty()) {
            for (var item : net.minecraft.registry.Registries.ITEM) {
                String id = net.minecraft.registry.Registries.ITEM.getId(item).toString();
                if (cfg.dropMark.contains(id) || cfg.dropLock.contains(id)) result.add(item);
            }
            java.util.Collections.addAll(result, net.minecraft.item.Items.TOTEM_OF_UNDYING,
                    net.minecraft.item.Items.END_CRYSTAL, net.minecraft.item.Items.OBSIDIAN,
                    net.minecraft.item.Items.NETHERITE_SWORD, net.minecraft.item.Items.ENDER_PEARL,
                    net.minecraft.item.Items.GOLDEN_APPLE, net.minecraft.item.Items.ELYTRA);
        } else {
            for (var item : net.minecraft.registry.Registries.ITEM) {
                String text = new net.minecraft.item.ItemStack(item).getName().getString().toLowerCase()
                        + " " + net.minecraft.registry.Registries.ITEM.getId(item).getPath();
                if (item != net.minecraft.item.Items.AIR && text.contains(q)) result.add(item);
            }
        }
        return result.stream().limit(6).toList();
    }

    private void renderDrops(DrawContext ctx, int x, int y) {
        ctx.drawTextWithShadow(textRenderer, "Oben suchen. Klick auf Markieren / Q-Schutz.", x + 94, y + 27, 0xFF999999);
        var list = drops();
        for (int i = 0; i < list.size(); i++) {
            var item = list.get(i);
            String id = net.minecraft.registry.Registries.ITEM.getId(item).toString();
            int ry = y + 40 + i * 30;
            ctx.fill(x + 94, ry, x + 382, ry + 27, 0xFF261214);
            var stack = new net.minecraft.item.ItemStack(item);
            ctx.drawItem(stack, x + 99, ry + 5);
            ctx.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(stack.getName().getString(), 130),
                    x + 120, ry + 10, 0xFFFFFFFF);
            boolean mark = RedClient.config.dropMark.contains(id), lock = RedClient.config.dropLock.contains(id);
            ctx.fill(x + 254, ry + 4, x + 316, ry + 23, mark ? 0xFFE02828 : 0xFF3A1C20);
            ctx.drawCenteredTextWithShadow(textRenderer, "Markieren", x + 285, ry + 10, 0xFFFFFFFF);
            ctx.fill(x + 320, ry + 4, x + 378, ry + 23, lock ? 0xFFE02828 : 0xFF3A1C20);
            ctx.drawCenteredTextWithShadow(textRenderer, "Q-Schutz", x + 349, ry + 10, 0xFFFFFFFF);
        }
    }

    private boolean clickDrops(double mx, double my, int button, int x, int y) {
        var list = drops();
        if (my < y + 40 || mx < x + 254 || mx >= x + 378) return false;
        int i = (int) ((my - y - 40) / 30);
        if (i >= list.size()) return false;
        String id = net.minecraft.registry.Registries.ITEM.getId(list.get(i)).toString();
        var set = mx < x + 318 ? RedClient.config.dropMark : RedClient.config.dropLock;
        if (!set.remove(id)) set.add(id);
        RedClient.config.save();
        return true;
    }

    private void renderCrystals(DrawContext ctx, int x, int y) {
        var cfg = RedClient.config;
        String[] rows = {
            "Größe: " + cfg.get("crystal.size", 100) + " %",
            "Drehtempo: " + cfg.get("crystal.speed", 100) + " %",
            "Markierung: " + (cfg.on("crystalbox") ? "An" : "Aus"),
            "Markierungsfarbe: " + WorldFx.NAMES[WorldFx.index("crystal")]
        };
        for (int i = 0; i < rows.length; i++) {
            int ry = y + 28 + i * 29;
            ctx.fill(x + 94, ry, x + 382, ry + 26, 0xFF261214);
            ctx.drawTextWithShadow(textRenderer, rows[i], x + 102, ry + 9, 0xFFFFFFFF);
        }
        ctx.drawTextWithShadow(textRenderer, "Linksklick: mehr, Rechtsklick: weniger", x + 94, y + 150, 0xFF999999);
    }

    private boolean clickCrystals(double mx, double my, int button, int x, int y) {
        if (mx < x + 94 || mx >= x + 382 || my < y + 28 || my >= y + 28 + 4 * 29) return false;
        var cfg = RedClient.config;
        int step = button == 0 ? 1 : -1;
        switch ((int) ((my - y - 28) / 29)) {
            case 0 -> cfg.values.put("crystal.size", Math.max(25, Math.min(150, cfg.get("crystal.size", 100) + step * 25)));
            case 1 -> cfg.values.put("crystal.speed", Math.max(0, Math.min(300, cfg.get("crystal.speed", 100) + step * 50)));
            case 2 -> cfg.flip("crystalbox");
            default -> cfg.values.put("crystal.color", Math.floorMod(cfg.get("crystal.color", 0) + step, WorldFx.NAMES.length));
        }
        cfg.save();
        return true;
    }

    private int left() { return width / 2 - 195; }
    private int top() { return height / 2 - 118; }

    private static String[] choices(int row) {
        if (row == 0) return WorldFx.BACK;
        if (row == 1) return WorldFx.HEAD;
        if (row == 2) return WorldFx.AURA;
        if (row == 6) return WorldFx.FIST;
        String[] names = new String[WorldFx.NAMES.length + 1];
        names[0] = "Aus";
        System.arraycopy(WorldFx.NAMES, 0, names, 1, WorldFx.NAMES.length);
        return names;
    }

    private static boolean isDots(int row) { return row == 3 || row == 5; }

    static void circle(DrawContext ctx, int cx, int cy, int r, int color) {
        for (int y = -r; y <= r; y++) {
            int w = (int) Math.round(Math.sqrt(r * r - y * y));
            ctx.fill(cx - w, cy + y, cx + w + 1, cy + y + 1, color);
        }
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        super.render(ctx, mx, my, delta);
        var cfg = RedClient.config;
        int x = left(), y = top();
        ctx.fill(x, y, x + 390, y + 237, 0xF0180A0C);
        ctx.fill(x + 389, y, x + 390, y + 237, 0xFFE02828);
        ctx.drawTextWithShadow(textRenderer, "\uE000 RedClient", x + 6, y + 9, 0xFFFF3B3B);
        ctx.drawTextWithShadow(textRenderer, TABS[tab], x + 98, y + 9, 0xFFFFFFFF);
        for (int i = 0; i < TABS.length; i++) {
            int ty = y + 28 + i * 24;
            if (i == tab) {
                ctx.fill(x + 4, ty, x + 86, ty + 20, 0xFF3A2A2C);
                ctx.fill(x + 6, ty + 4, x + 8, ty + 16, 0xFFFF3B3B);
            }
            ctx.drawTextWithShadow(textRenderer, TABS[i], x + 12, ty + 6, 0xFFFFFFFF);
        }

        searchField.render(ctx, mx, my, delta);
        boolean searching = !query.isBlank() && tab != 6;
        if (nick != null) nick.visible = friends.visible = !searching;

        if (tab == 6) { renderDrops(ctx, x, y); return; }
        if (!searching && tab == 7) { renderCrystals(ctx, x, y); return; }
        if (!searching && tab == 5) {
            renderPacks(ctx, x, y);
            return;
        }

        if (!searching && tab == 3) {
            for (int i = 0; i < ROWS.length; i++) {
                int ry = y + 28 + i * 29;
                ctx.fill(x + 94, ry, x + 382, ry + 26, 0xFF261214);
                ctx.drawTextWithShadow(textRenderer, ROWS[i], x + 102, ry + 9, 0xFFFFFFFF);
                int value = cfg.get(KEYS[i], 0);
                if (isDots(i)) {
                    for (int d = 0; d < WorldFx.NAMES.length; d++) {
                        int cx = x + 222 + d * 16;
                        if (d == value) circle(ctx, cx, ry + 13, 7, 0xFFFFFFFF);
                        circle(ctx, cx, ry + 13, 5, 0xFF000000 | RedClient.nameColor(d));
                    }
                } else {
                    circle(ctx, x + 250, ry + 13, 8, 0xFF3A1C20);
                    circle(ctx, x + 368, ry + 13, 8, 0xFF3A1C20);
                    ctx.drawCenteredTextWithShadow(textRenderer, "<", x + 250, ry + 9, 0xFFFFFFFF);
                    ctx.drawCenteredTextWithShadow(textRenderer, ">", x + 368, ry + 9, 0xFFFFFFFF);
                    ctx.drawCenteredTextWithShadow(textRenderer, choices(i)[value], x + 309, ry + 9, 0xFFFF3B3B);
                }
            }
            return;
        }

        if (nick != null && !searching) {
            ctx.drawTextWithShadow(textRenderer, "Nick Changer", x + 94, y + 103, 0xFFFFFFFF);
            ctx.drawTextWithShadow(textRenderer, "Ändert den Namen nur auf deinem Bildschirm.", x + 94, y + 124, 0xFF999999);
            nick.render(ctx, mx, my, delta);
            ctx.drawTextWithShadow(textRenderer, "Freunde mit Mod", x + 94, y + 157, 0xFFFFFFFF);
            ctx.drawTextWithShadow(textRenderer, "Namen mit Komma trennen.", x + 94, y + 178, 0xFF999999);
            friends.render(ctx, mx, my, delta);
        }

        String[][] cards = cards();
        for (int i = 0; i < cards.length; i++) {
            String id = cards[i][0];
            int cx = x + 94 + (i % 2) * 146, cy = y + 28 + (i / 2) * 29;
            boolean hover = mx >= cx && mx < cx + 142 && my >= cy && my < cy + 26;
            ctx.fill(cx, cy, cx + 142, cy + 26, hover ? 0xFF3A1C20 : 0xFF261214);
            ctx.drawTextWithShadow(textRenderer, cards[i][1], cx + 6, cy + 9, 0xFFFFFFFF);
            if (id.equals("hitboxColor")) {
                circle(ctx, cx + 126, cy + 13, 6, WorldFx.argb("hitbox"));
            } else {
                boolean on = cfg.on(id);
                ctx.fill(cx + 116, cy + 8, cx + 136, cy + 18, on ? 0xFFE02828 : 0xFF444048);
                int knob = cx + (on ? 127 : 117);
                ctx.fill(knob, cy + 9, knob + 8, cy + 17, 0xFFFFFFFF);
            }
        }
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mx = click.x(), my = click.y();
        int button = click.button(), x = left(), y = top();
        if (button > 1) return super.mouseClicked(click, doubled);
        var cfg = RedClient.config;
        for (int i = 0; i < TABS.length; i++) {
            int ty = y + 28 + i * 24;
            if (mx >= x + 4 && mx < x + 86 && my >= ty && my < ty + 20) { tab = i; query = ""; clearAndInit(); return true; }
        }
        if (my < y + 24) return super.mouseClicked(click, doubled);
        boolean searching = !query.isBlank() && tab != 6;
        if (tab == 6) return clickDrops(mx, my, button, x, y) || super.mouseClicked(click, doubled);
        if (!searching && tab == 7) return clickCrystals(mx, my, button, x, y) || super.mouseClicked(click, doubled);
        if (!searching && tab == 5) return clickPacks(mx, my, x, y) || super.mouseClicked(click, doubled);
        if (!searching && tab == 3) {
            for (int i = 0; i < ROWS.length; i++) {
                int ry = y + 28 + i * 29;
                if (my < ry || my >= ry + 26) continue;
                if (isDots(i)) {
                    int d = (int) Math.floor((mx - (x + 214)) / 16);
                    if (d >= 0 && d < WorldFx.NAMES.length) cfg.values.put(KEYS[i], d);
                } else {
                    int step = mx >= x + 242 && mx < x + 259 ? -1 : mx >= x + 360 && mx < x + 377 ? 1 : 0;
                    cfg.values.put(KEYS[i], Math.floorMod(cfg.get(KEYS[i], 0) + step, choices(i).length));
                }
                cfg.save();
                return true;
            }
            return super.mouseClicked(click, doubled);
        }
        String[][] cards = cards();
        for (int i = 0; i < cards.length; i++) {
            int cx = x + 94 + (i % 2) * 146, cy = y + 28 + (i / 2) * 29;
            if (mx < cx || mx >= cx + 142 || my < cy || my >= cy + 26) continue;
            String id = cards[i][0];
            if (id.equals("hitboxColor")) {
                cfg.values.put("hitbox.color", Math.floorMod(cfg.get("hitbox.color", 0) + (button == 0 ? 1 : -1), WorldFx.NAMES.length));
            } else if (button == 1) {
                client.setScreen(new SettingsScreen(this, id, cards[i][1]));
                return true;
            } else cfg.flip(id);
            if (id.equals("hit")) RedClient.applyHitColor();
            cfg.save();
            return true;
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean shouldPause() { return false; }
}
