package pdfreader.core;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Mini-lettore/scrittore TOML (senza dipendenze esterne): supporta chiavi
 * piatte `chiave = valore` e una sezione `[shortcut]`; valori stringa (tra
 * virgolette), interi e booleani. Sufficiente per il file impostazioni.toml.
 */
public final class Toml {

    private Toml() {
    }

    /** Legge un file TOML in una mappa chiave -> valore grezzo (stringa). */
    public static Map<String, String> parse(Path file) throws IOException {
        Map<String, String> out = new LinkedHashMap<>();
        if (!Files.isRegularFile(file)) {
            return out;
        }
        String section = "";
        for (String line : Files.readAllLines(file)) {
            String t = line.trim();
            if (t.isEmpty() || t.startsWith("#")) {
                continue;
            }
            if (t.startsWith("[") && t.endsWith("]")) {
                section = t.substring(1, t.length() - 1).trim() + ".";
                continue;
            }
            int eq = t.indexOf('=');
            if (eq < 0) {
                continue;
            }
            String key = t.substring(0, eq).trim();
            String val = t.substring(eq + 1).trim();
            out.put(section + key, val);
        }
        return out;
    }

    public static String getString(Map<String, String> m, String key, String def) {
        String v = m.get(key);
        if (v == null) {
            return def;
        }
        if (v.length() >= 2 && v.startsWith("\"") && v.endsWith("\"")) {
            return v.substring(1, v.length() - 1);
        }
        return v;
    }

    public static int getInt(Map<String, String> m, String key, int def) {
        try {
            return Integer.parseInt(getString(m, key, String.valueOf(def)).trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    public static boolean getBool(Map<String, String> m, String key, boolean def) {
        return Boolean.parseBoolean(getString(m, key, String.valueOf(def)));
    }

    public static String quote(String s) {
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    /**
     * Scrive il file TOML: prima le chiavi piatte, poi la sezione [shortcut].
     * I valori numerici/booleani sono scritti senza virgolette, gli altri quotati.
     */
    public static void write(Path file, Map<String, String> flat, Map<String, String> shortcutSection)
            throws IOException {
        StringBuilder sb = new StringBuilder("# impostazioni lecteur-pdf\n");
        for (Map.Entry<String, String> e : flat.entrySet()) {
            String v = e.getValue();
            sb.append(e.getKey()).append(" = ");
            if (v.matches("-?\\d+") || v.equalsIgnoreCase("true") || v.equalsIgnoreCase("false")) {
                sb.append(v.toLowerCase(java.util.Locale.ROOT));
            } else {
                sb.append(quote(v));
            }
            sb.append('\n');
        }
        if (!shortcutSection.isEmpty()) {
            sb.append("\n[shortcut]\n");
            for (Map.Entry<String, String> e : shortcutSection.entrySet()) {
                sb.append(e.getKey()).append(" = ").append(quote(e.getValue())).append('\n');
            }
        }
        Files.createDirectories(file.getParent());
        Files.writeString(file, sb.toString());
    }
}
