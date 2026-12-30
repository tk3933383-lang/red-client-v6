package de.redclient;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.*;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.Box;
import java.util.*;

public class WorldFx {
    public static final String[] NAMES = {"Rot", "Orange", "Gelb", "Weiß", "Pink", "Lila", "Hellblau", "Grün", "Blau", "Koralle"};
    static final float[][] RGB = {{1, .1f, .1f}, {1, .6f, .2f}, {1, .9f, .2f}, {1, 1, 1}, {1, .3f, .8f},
            {.7f, .4f, 1}, {.35f, .8f, 1}, {.3f, 1, .6f}, {.2f, .3f, 1}, {1, .35f, .45f}};
    static int index(String id) { return Math.floorMod(RedClient.config.get(id + ".color", 0), NAMES.length); }
    static float[] rgb(String id) { return RGB[index(id)]; }
    static int argb(String id) {
        float[] k = rgb(id);
        return 0xFF000000 | (int) (k[0] * 255) << 16 | (int) (k[1] * 255) << 8 | (int) (k[2] * 255);
    }

    private record Mark(Vec3d pos, long time) {}
    private static final Deque<Mark> trail = new ArrayDeque<>(), jumps = new ArrayDeque<>(), beams = new ArrayDeque<>();
    private static final Map<LivingEntity, Long> hit = new HashMap<>();
    private static boolean wasOnGround;

    static void register() {
        AttackEntityCallback.EVENT.register((player, world, hand, entity, result) -> {
            if (world.isClient() && entity instanceof LivingEntity l) hit.put(l, System.currentTimeMillis());
            return ActionResult.PASS;
        });
        ClientTickEvents.END_CLIENT_TICK.register(WorldFx::tick);
        WorldRenderEvents.AFTER_ENTITIES.register(WorldFx::render);
    }

    private static void tick(MinecraftClient c) {
        var p = c.player;
        if (p == null) { trail.clear(); jumps.clear(); beams.clear(); hit.clear(); return; }
        long now = System.currentTimeMillis();
        if (wasOnGround && !p.isOnGround() && p.getVelocity().y > 0) jumps.add(new Mark(p.getEntityPos(), now));
        wasOnGround = p.isOnGround();
        if (trail.isEmpty() || trail.peekLast().pos().squaredDistanceTo(p.getEntityPos()) > .04)
            trail.add(new Mark(p.getEntityPos(), now));
        trail.removeIf(m -> now - m.time() > cfgTime());
        jumps.removeIf(m -> now - m.time() > 800);
        beams.removeIf(m -> now - m.time() > 1500);
        hit.entrySet().removeIf(e -> {
            if (e.getKey().isDead()) { beams.add(new Mark(e.getKey().getEntityPos(), now)); return true; }
            return now - e.getValue() > 5000;
        });
    }

    private static long cfgTime() { return RedClient.config.get("trail.time", 2) * 1000L; }

    private static void render(WorldRenderContext ctx) {
        MinecraftClient c = MinecraftClient.getInstance();
        if (c.player == null || c.world == null || ctx.consumers() == null) return;
        Config cfg = RedClient.config;
        MatrixStack m = ctx.matrices();
        Vec3d cam = c.gameRenderer.getCamera().getCameraPos();
        VertexConsumer v = ctx.consumers().getBuffer(RenderLayers.lines());
        float delta = c.getRenderTickCounter().getTickProgress(false);
        long now = System.currentTimeMillis();
        m.push();
        m.translate(-cam.x, -cam.y, -cam.z);

        if (cfg.on("hitbox")) {
            float[] k = rgb("hitbox");
            for (var e : c.world.getEntities()) {
                if (e == c.player || !(e instanceof LivingEntity) || e.isInvisible()) continue;
                var box = e.getBoundingBox().offset(e.getLerpedPos(delta).subtract(e.getEntityPos()));
                // 12 Kanten: jede verbindet zwei Ecken, die sich in einer Achse unterscheiden
                for (int i = 0; i < 8; i++)
                    for (int bit = 1; bit < 8; bit <<= 1)
                        if ((i & bit) == 0) line(m, v, corner(box, i), corner(box, i | bit), k);
            }
        }
        for (var e : c.world.getEntities()) {
            String kind = null;
            if (e instanceof net.minecraft.entity.ItemEntity item && cfg.dropMark.contains(
                    net.minecraft.registry.Registries.ITEM.getId(item.getStack().getItem()).toString())) kind = "drop";
            else if (e instanceof net.minecraft.entity.decoration.EndCrystalEntity && cfg.on("crystalbox")) kind = "crystal";
            if (kind == null) continue;
            var area = e.getBoundingBox().offset(e.getLerpedPos(delta).subtract(e.getEntityPos()));
            for (int i = 0; i < 8; i++)
                for (int bit = 1; bit < 8; bit <<= 1)
                    if ((i & bit) == 0) line(m, v, corner(area, i), corner(area, i | bit), rgb(kind));
        }
        if (cfg.on("trail")) {
            Vec3d last = null;
            for (Mark t : trail) {
                Vec3d pos = t.pos().add(0, .1, 0);
                if (last != null && last.squaredDistanceTo(pos) < 9) line(m, v, last, pos, rgb("trail"));
                last = pos;
            }
        }
        if (cfg.on("jump")) for (Mark j : jumps) {
            double r = .3 + (now - j.time()) / 800.0 * cfg.get("jump.size", 2) * .7;
            Vec3d last = j.pos().add(r, .05, 0);
            for (int i = 1; i <= 32; i++) {
                double a = i * Math.PI / 16;
                Vec3d next = j.pos().add(Math.cos(a) * r, .05, Math.sin(a) * r);
                line(m, v, last, next, rgb("jump"));
                last = next;
            }
        }
        if (cfg.on("kill")) for (Mark b : beams) {
            float[] k = rgb("kill");
            for (int i = 0; i < 9; i++) {
                Vec3d base = b.pos().add((i % 3 - 1) * .08, 0, (i / 3 - 1) * .08);
                line(m, v, base, base.add(0, cfg.get("kill.height", 20), 0), k);
            }
        }
        if (!c.options.getPerspective().isFirstPerson() && !c.player.isInvisible()) cosmetics(c, m, v, delta, now);
        m.pop();
    }

    // Nur auf deinem Bildschirm sichtbar
    public static final String[] BACK = {"Keine", "Engelsflügel", "Dämonenflügel", "Umhang", "Schmetterling", "Katanas", "Bambus"};
    public static final String[] HEAD = {"Keine", "China-Hut", "Zylinder", "Heiligenschein", "Hörner", "Krone"};
    public static final String[] AURA = {"Keine", "Ringe", "Kristalle", "Sterne", "Herzen"};
    public static final String[] FIST = {"Keine", "Muay Thai"};

    private static float width = 2f;

    private static float[] mix(double t) {
        float[] a = RGB[RedClient.config.get("cos.color", 0)], b = RGB[RedClient.config.get("cos.color2", 0)];
        float f = (float) Math.max(0, Math.min(1, t));
        return new float[]{a[0] + (b[0] - a[0]) * f, a[1] + (b[1] - a[1]) * f, a[2] + (b[2] - a[2]) * f};
    }

    private static Vec3d ring(Vec3d center, double r, double angle) {
        return center.add(Math.cos(angle) * r, 0, Math.sin(angle) * r);
    }

    // Geschlossene Fläche: sehr dicht gezeichnet, damit keine Streifen bleiben
    private static void quad(MatrixStack m, VertexConsumer v, Vec3d a, Vec3d b, Vec3d c, Vec3d d, float[] k) {
        int n = (int) Math.ceil(Math.max(a.distanceTo(d), b.distanceTo(c)) / .006) + 1;
        width = 5f;
        for (int i = 0; i <= n; i++) line(m, v, a.lerp(d, i / (double) n), b.lerp(c, i / (double) n), k);
        width = 2f;
    }

    private static void fill(MatrixStack m, VertexConsumer v, Vec3d a, Vec3d b, Vec3d c, float[] k) {
        quad(m, v, a, b, c, a, k);
    }

    // Balken von a nach b mit Breite (seitlich) als zwei gekreuzte Flächen
    private static void bar(MatrixStack m, VertexConsumer v, Vec3d a, Vec3d b, Vec3d side, Vec3d depth, float[] k) {
        quad(m, v, a.add(side), b.add(side), b.subtract(side), a.subtract(side), k);
        quad(m, v, a.add(depth), b.add(depth), b.subtract(depth), a.subtract(depth), k);
    }

    private static void cosmetics(MinecraftClient c, MatrixStack m, VertexConsumer v, float delta, long now) {
        Config cfg = RedClient.config;
        int back = cfg.get("cos.back", 0), head = cfg.get("cos.head", 0), aura = cfg.get("cos.aura", 0);
        Vec3d feet = c.player.getLerpedPos(delta);
        double h = c.player.getHeight();
        Vec3d crown = feet.add(0, h + .02, 0);
        double yaw = Math.toRadians(c.player.bodyYaw);
        Vec3d behind = new Vec3d(Math.sin(yaw), 0, -Math.cos(yaw)), right = new Vec3d(Math.cos(yaw), 0, Math.sin(yaw));
        Vec3d up = new Vec3d(0, 1, 0);

        for (int i = 0; i < 24; i++) {
            double a = i * Math.PI / 12, b = (i + 1) * Math.PI / 12, t = i / 23.0;
            if (head == 1) {
                fill(m, v, crown.add(0, .3, 0), ring(crown, .6, a), ring(crown, .6, b), mix(t));
            } else if (head == 2) {
                Vec3d top = crown.add(0, .45, 0);
                quad(m, v, ring(crown, .25, a), ring(crown, .25, b), ring(top, .25, b), ring(top, .25, a), mix(0));
                quad(m, v, ring(crown, .25, a), ring(crown, .25, b), ring(crown, .42, b), ring(crown, .42, a), mix(1));
                fill(m, v, top, ring(top, .25, a), ring(top, .25, b), mix(0));
            } else if (head == 3) {
                Vec3d mid = crown.add(0, .4, 0);
                quad(m, v, ring(mid, .25, a), ring(mid, .25, b), ring(mid, .34, b), ring(mid, .34, a), mix(t));
            } else if (head == 5) {
                Vec3d top = crown.add(0, .13, 0);
                quad(m, v, ring(crown, .3, a), ring(crown, .3, b), ring(top, .3, b), ring(top, .3, a), mix(.2));
                if (i % 4 == 0) fill(m, v, ring(top, .3, a), ring(top, .3, a + Math.PI / 6),
                        ring(top.add(0, .14, 0), .32, a + Math.PI / 12), mix(1));
            }
            if (aura == 1) {
                Vec3d mid = feet.add(0, .1 + (Math.sin(now / 400.0) + 1) * h / 2, 0);
                line(m, v, ring(mid, .7, a), ring(mid, .7, b), mix(t));
            }
        }

        if (head == 4) for (int side = -1; side <= 1; side += 2) {
            Vec3d base = crown.add(right.multiply(side * .15));
            Vec3d tip = base.add(right.multiply(side * .25)).add(0, .35, 0);
            fill(m, v, base.subtract(right.multiply(.07)), base.add(right.multiply(.07)), tip, mix(.5));
        }

        Vec3d root = feet.add(behind.multiply(.2)).add(0, h * .68, 0);
        if (back == 1 || back == 2 || back == 4) {
            double flap = Math.sin(now / 300.0) * .2;
            for (int side = -1; side <= 1; side += 2) {
                Vec3d out = right.multiply(side).add(behind.multiply(.3 + flap));
                if (back == 1) { // drei Lagen Federn
                    Vec3d elbow = root.add(out.multiply(.55)).add(0, .45, 0), tip = root.add(out.multiply(1.25)).add(0, .7, 0);
                    bar(m, v, root, elbow, up.multiply(.06), behind.multiply(.03), mix(0));
                    bar(m, v, elbow, tip, up.multiply(.045), behind.multiply(.03), mix(0));
                    for (int f = 0; f <= 9; f++) {
                        double s = f / 9.0;
                        Vec3d from = s < .5 ? root.lerp(elbow, s * 2) : elbow.lerp(tip, s * 2 - 1);
                        Vec3d end = from.add(out.multiply(s * .25)).add(0, -.35 - .45 * s, 0);
                        fill(m, v, from.add(out.multiply(-.07)), from.add(out.multiply(.09)), end, mix(s));
                    }
                } else if (back == 2) {
                    Vec3d tip = root.add(out.multiply(1.1)).add(0, .65, 0), last = tip;
                    for (int f = 0; f < 5; f++) {
                        Vec3d end = root.add(out.multiply(1.15 - f * .22)).add(0, -.15 - f % 2 * .35, 0);
                        fill(m, v, root, last, end, mix(f / 4.0));
                        last = end;
                    }
                } else {
                    for (int part = 0; part < 2; part++) {
                        double cx = part == 0 ? .55 : .4, cy = part == 0 ? .25 : -.3, r = part == 0 ? .4 : .27;
                        for (int i = 0; i < 16; i++) {
                            double a = i * Math.PI / 8, b = (i + 1) * Math.PI / 8;
                            fill(m, v, root, root.add(out.multiply(cx + Math.cos(a) * r)).add(0, cy + Math.sin(a) * r, 0),
                                    root.add(out.multiply(cx + Math.cos(b) * r)).add(0, cy + Math.sin(b) * r, 0), mix(i / 15.0));
                        }
                    }
                }
            }
        } else if (back == 3) {
            Vec3d top = feet.add(behind.multiply(.18)).add(0, h * .76, 0);
            double swing = .15 + Math.min(.6, c.player.getVelocity().horizontalLength() * 2);
            Vec3d low = top.add(behind.multiply(swing)).add(0, -h * .6, 0);
            quad(m, v, top.add(right.multiply(-.26)), top.add(right.multiply(.26)),
                    low.add(right.multiply(.32)), low.add(right.multiply(-.32)), mix(0));
        } else if (back == 5) { // zwei gekreuzte Katanas
            float[] dark = {.08f, .08f, .08f}, steel = {.85f, .88f, .92f}, gold = {.9f, .7f, .2f};
            Vec3d mid = feet.add(behind.multiply(.24)).add(0, h * .6, 0);
            for (int side = -1; side <= 1; side += 2) {
                Vec3d dir = right.multiply(side * .62).add(0, .78, 0);
                Vec3d across = right.multiply(.78).add(0, -side * .62, 0);
                Vec3d base = mid.add(behind.multiply(side * .03));
                Vec3d guard = base.add(dir.multiply(.3)), end = base.add(dir.multiply(-.6));
                bar(m, v, end, guard, across.multiply(.035), behind.multiply(.01), steel);
                bar(m, v, guard, guard.add(dir.multiply(.04)), across.multiply(.08), behind.multiply(.04), gold);
                bar(m, v, guard.add(dir.multiply(.04)), guard.add(dir.multiply(.34)), across.multiply(.028), behind.multiply(.02), dark);
                bar(m, v, guard.add(dir.multiply(.04)), guard.add(dir.multiply(.09)), across.multiply(.032), behind.multiply(.025), mix(0));
            }
        } else if (back == 6) { // Bambusbündel
            float[] green = {.35f, .7f, .2f}, joint = {.2f, .42f, .1f};
            for (int i = -1; i <= 1; i++) {
                Vec3d base = feet.add(behind.multiply(.26)).add(right.multiply(i * .13)).add(0, h * .3 + Math.abs(i) * .05, 0);
                Vec3d end = base.add(right.multiply(i * .06)).add(0, 1.15, 0);
                bar(m, v, base, end, right.multiply(.045), behind.multiply(.045), green);
                for (int k = 0; k <= 4; k++) {
                    Vec3d p = base.lerp(end, k / 4.0);
                    bar(m, v, p, p.add(0, .035, 0), right.multiply(.058), behind.multiply(.058), joint);
                }
                Vec3d leaf = base.lerp(end, .75);
                fill(m, v, leaf, leaf.add(right.multiply(i * .2 + .1)).add(0, .12, 0), leaf.add(right.multiply(i * .15 + .08)), green);
            }
        }

        if (cfg.get("cos.fist", 0) == 1) for (int side = -1; side <= 1; side += 2) {
            Vec3d hand = feet.add(right.multiply(side * .37)).add(0, h * .4, 0);
            Vec3d front = behind.multiply(-.15);
            bar(m, v, hand, hand.add(0, -.2, 0), right.multiply(.14), front, mix(0));
            bar(m, v, hand.add(0, .1, 0), hand, right.multiply(.1), front.multiply(.7), new float[]{.95f, .95f, .95f});
        }

        if (aura >= 2) for (int i = 0; i < 6; i++) {
            Vec3d p = ring(feet.add(0, h * .5 + Math.sin(now / 500.0 + i) * .4, 0), .9, now / 900.0 + i * Math.PI / 3);
            Vec3d sx = right.multiply(.12), sy = up.multiply(.12);
            if (aura == 2) {
                fill(m, v, p.add(sy.multiply(1.6)), p.add(sx.multiply(.6)), p.subtract(sx.multiply(.6)), mix(0));
                fill(m, v, p.subtract(sy.multiply(1.6)), p.add(sx.multiply(.6)), p.subtract(sx.multiply(.6)), mix(1));
            } else if (aura == 3) {
                for (int k = 0; k < 5; k++) {
                    double t = k * Math.PI * 2 / 5, d = Math.PI / 5;
                    Vec3d tip = p.add(sx.multiply(Math.sin(t) * 1.3)).add(sy.multiply(Math.cos(t) * 1.3));
                    Vec3d l = p.add(sx.multiply(Math.sin(t - d) * .5)).add(sy.multiply(Math.cos(t - d) * .5));
                    Vec3d r = p.add(sx.multiply(Math.sin(t + d) * .5)).add(sy.multiply(Math.cos(t + d) * .5));
                    fill(m, v, tip, l, r, mix(k / 4.0));
                    fill(m, v, p, l, r, mix(k / 4.0));
                }
            } else {
                for (int dir = -1; dir <= 1; dir += 2) {
                    Vec3d out = p.add(sx.multiply(dir)).add(sy.multiply(.4));
                    Vec3d top = p.add(sx.multiply(dir * .5)).add(sy);
                    fill(m, v, p.subtract(sy), p.add(sy.multiply(.4)), out, mix(.3));
                    fill(m, v, top, p.add(sy.multiply(.4)), out, mix(.7));
                }
            }
        }
    }

    private static Vec3d corner(Box b, int i) {
        return new Vec3d((i & 1) == 0 ? b.minX : b.maxX, (i & 2) == 0 ? b.minY : b.maxY,
                (i & 4) == 0 ? b.minZ : b.maxZ);
    }

    private static void line(MatrixStack m, VertexConsumer v, Vec3d a, Vec3d b, float[] k) {
        var entry = m.peek();
        Vec3d n = b.subtract(a).normalize();
        for (Vec3d p : new Vec3d[]{a, b})
            v.vertex(entry, (float) p.x, (float) p.y, (float) p.z).color(k[0], k[1], k[2], 1f)
             .normal(entry, (float) n.x, (float) n.y, (float) n.z).lineWidth(width);
    }
}
