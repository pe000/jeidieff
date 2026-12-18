package pdfreader.core;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Impostazioni persistenti in formato TOML nel file `impostazioni.toml`
 * nella radice della cartella del programma (la directory che contiene
 * classes/ oppure il jar): è lì che viene cercato.
 *
 * Chiavi: tema, velocita_rotella, scorrimento_continuo, cache_pagine_mb,
 * qualita_render, e la sezione [shortcut].
 */
public class Settings {

    public static final String FILE_NAME = "impostazioni.toml";
    public static final int DEFAULT_WHEEL_SPEED = 3;
    public static final int MIN_WHEEL_SPEED = 1;
    public static final int MAX_WHEEL_SPEED = 10;
    public static final int DEFAULT_CACHE_MB = 64;
    public static final int MIN_CACHE_MB = 16;
    public static final int MAX_CACHE_MB = 512;
    public static final String DEFAULT_QUALITY = "media";

    private final Path file;
    private String theme = Theme.CLASSICA.id();
    private int wheelSpeed = DEFAULT_WHEEL_SPEED;
    private boolean continuousScroll = true;   // scorrimento continuo di default
    private int cacheMb = DEFAULT_CACHE_MB;
    private String quality = DEFAULT_QUALITY;
    private final Map<String, String> shortcuts = new LinkedHashMap<>();

    public Settings() {
        this(defaultFile());
    }

    public Settings(Path file) {
        this.file = file;
        load();
    }

    /** Radice del programma: directory che contiene classes/ (o il jar). */
    public static Path programRoot() {
        try {
            Path codeSource = Path.of(pdfreader.Main.class.getProtectionDomain()
                    .getCodeSource().getLocation().toURI()).toAbsolutePath();
            if (Files.isDirectory(codeSource)) {
                // es. <root>/out oppure <root>/classes -> la radice e' il parent
                Path parent = codeSource.getParent();
                return parent != null ? parent : codeSource;
            }
            return codeSource.getParent(); // jar -> cartella del jar
        } catch (Exception e) {
            return Path.of("").toAbsolutePath();
        }
    }

    /** File delle impostazioni: <radice programma>/impostazioni.toml */
    public static Path defaultFile() {
        return programRoot().resolve(FILE_NAME);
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

    public boolean isContinuousScroll() {
        return continuousScroll;
    }

    public void setContinuousScroll(boolean continuousScroll) {
        this.continuousScroll = continuousScroll;
    }

    public int getCachePagineMb() {
        return cacheMb;
    }

    public void setCachePagineMb(int mb) {
        this.cacheMb = Math.max(MIN_CACHE_MB, Math.min(MAX_CACHE_MB, mb));
    }

    public String getQualitaRender() {
        return quality;
    }

    public void setQualitaRender(String quality) {
        this.quality = quality;
    }

    /** Scala massima di render in base alla qualità scelta (per CPU/RAM deboli). */
    public float maxRenderScale() {
        return switch (quality) {
            case "alta" -> 4.0f;
            case "bassa" -> 1.5f;
            default -> 2.5f; // media
        };
    }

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
        Map<String, String> m;
        try {
            m = Toml.parse(file);
        } catch (Exception e) {
            return;
        }
        // byId normalizza: qualsiasi valore non valido torna al tema di default
        theme = Theme.byId(Toml.getString(m, "tema", theme)).id();
        setWheelSpeed(Toml.getInt(m, "velocita_rotella", wheelSpeed));
        continuousScroll = Toml.getBool(m, "scorrimento_continuo", continuousScroll);
        setCachePagineMb(Toml.getInt(m, "cache_pagine_mb", cacheMb));
        quality = Toml.getString(m, "qualita_render", quality);
        for (String name : m.keySet()) {
            if (name.startsWith("shortcut.")) {
                shortcuts.put(name.substring("shortcut.".length()), Toml.getString(m, name, ""));
            }
        }
    }

    public void save() {
        Map<String, String> flat = new LinkedHashMap<>();
        flat.put("tema", theme);
        flat.put("velocita_rotella", String.valueOf(wheelSpeed));
        flat.put("scorrimento_continuo", String.valueOf(continuousScroll));
        flat.put("cache_pagine_mb", String.valueOf(cacheMb));
        flat.put("qualita_render", quality);
        try {
            Toml.write(file, flat, shortcuts);
        } catch (Exception ignored) {
            // senza permessi di scrittura le impostazioni restano in memoria
        }
    }
}
