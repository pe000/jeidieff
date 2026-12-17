package pdfreader.core;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;

/**
 * Impostazioni persistenti dell'applicazione (tema, velocità rotella,
 * shortcut personalizzati), salvate in un file properties:
 * default ~/.pdfreader/settings.properties
 */
public class Settings {

    public static final int DEFAULT_WHEEL_SPEED = 3;
    public static final int MIN_WHEEL_SPEED = 1;
    public static final int MAX_WHEEL_SPEED = 10;

    private final Path file;
    private String theme = Theme.CLASSICA.id();
    private int wheelSpeed = DEFAULT_WHEEL_SPEED;
    private final Map<String, String> shortcuts = new LinkedHashMap<>();

    public Settings() {
        this(defaultFile());
    }

    public Settings(Path file) {
        this.file = file;
        load();
    }

    public static Path defaultFile() {
        return Path.of(System.getProperty("user.home"), ".pdfreader", "settings.properties");
    }

    public Path getFile() {
        return file;
    }

    public String getTheme() {
        return theme;
    }

    public void setTheme(String theme) {
        this.theme = theme;
    }

    public int getWheelSpeed() {
        return wheelSpeed;
    }

    public void setWheelSpeed(int wheelSpeed) {
        this.wheelSpeed = Math.max(MIN_WHEEL_SPEED, Math.min(MAX_WHEEL_SPEED, wheelSpeed));
    }

    /** Shortcut salvato per un comando (formato KeyStroke.toString()), o null. */
    public String getShortcut(String commandId) {
        return shortcuts.get(commandId);
    }

    public void setShortcut(String commandId, String keyStrokeOrNull) {
        if (keyStrokeOrNull == null) {
            shortcuts.remove(commandId);
        } else {
            shortcuts.put(commandId, keyStrokeOrNull);
        }
    }

    public Map<String, String> getShortcuts() {
        return Map.copyOf(shortcuts);
    }

    public void load() {
        if (!Files.isRegularFile(file)) {
            return;
        }
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(file)) {
            p.load(in);
        } catch (IOException ignored) {
            return;
        }
        theme = p.getProperty("theme", theme);
        try {
            setWheelSpeed(Integer.parseInt(p.getProperty("wheel.speed", String.valueOf(wheelSpeed))));
        } catch (NumberFormatException ignored) {
        }
        for (String name : p.stringPropertyNames()) {
            if (name.startsWith("shortcut.")) {
                shortcuts.put(name.substring("shortcut.".length()), p.getProperty(name));
            }
        }
    }

    public void save() {
        Properties p = new Properties();
        p.setProperty("theme", theme);
        p.setProperty("wheel.speed", String.valueOf(wheelSpeed));
        for (Map.Entry<String, String> e : shortcuts.entrySet()) {
            p.setProperty("shortcut." + e.getKey(), e.getValue());
        }
        try {
            Files.createDirectories(file.getParent());
            try (OutputStream out = Files.newOutputStream(file)) {
                p.store(out, "impostazioni lettore-pdf");
            }
        } catch (IOException ignored) {
            // senza permessi di scrittura le impostazioni restano in memoria
        }
    }
}
