package de.redclient;

import com.google.gson.Gson;
import net.fabricmc.loader.api.FabricLoader;
import java.nio.file.*;
import java.util.*;

public class Config {
    public boolean noParticles = true;
    public String nick = "", friends = "";
    public Set<String> dropMark = new HashSet<>(), dropLock = new HashSet<>();
    public boolean isFriend(String name) {
        for (String f : friends.split(",")) if (f.trim().equalsIgnoreCase(name)) return true;
        return false;
    }
    public Map<String, Integer> values = new HashMap<>();
    public int get(String key, int def) { return values.getOrDefault(key, def); }
    public Map<String, Boolean> toggles = new HashMap<>();

    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("redclient2.json");

    public boolean on(String id) { return toggles.getOrDefault(id, !id.equals("spotify") && !id.equals("crystalbox")); }
    public void flip(String id) { toggles.put(id, !on(id)); }

    static Config load() {
        try {
            Config c = new Gson().fromJson(Files.readString(FILE), Config.class);
            if (c != null) return c;
        } catch (Exception ignored) {}
        return new Config();
    }

    public void save() {
        try { Files.writeString(FILE, new Gson().toJson(this)); } catch (Exception ignored) {}
    }
}
