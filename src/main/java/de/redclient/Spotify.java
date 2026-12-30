package de.redclient;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

// Liest unter Windows den Fenstertitel der Spotify-App ("Künstler - Titel")
public class Spotify {
    private static volatile String song = "";
    private static long lastCheck = 0;

    public static String current() {
        long now = System.currentTimeMillis();
        if (now - lastCheck > 4000 && System.getProperty("os.name").startsWith("Windows")) {
            lastCheck = now;
            Thread t = new Thread(Spotify::read);
            t.setDaemon(true);
            t.start();
        }
        return song;
    }

    private static void read() {
        try {
            Process p = new ProcessBuilder("powershell", "-NoProfile", "-Command",
                    "[Console]::OutputEncoding=[Text.Encoding]::UTF8; (Get-Process Spotify -ErrorAction SilentlyContinue"
                    + " | Where-Object {$_.MainWindowTitle}).MainWindowTitle").redirectErrorStream(true).start();
            if (!p.waitFor(3, TimeUnit.SECONDS)) { p.destroyForcibly(); return; }
            String title = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8)).readLine();
            // Pausiert heißt das Fenster nur "Spotify ..."
            song = title == null || !title.contains(" - ") ? "" : title.trim();
        } catch (Exception e) {
            song = "";
        }
    }
}
