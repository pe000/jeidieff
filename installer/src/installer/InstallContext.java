package installer;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/**
 * Contesto condiviso fra gli step: directory sorgente/destinazione, opzioni
 * da riga di comando e attributi arbitrari per far comunicare i passi
 * (es. CompileStep salva il percorso delle classi, AssembleStep lo usa).
 */
public class InstallContext {

    private final Path projectDir;
    private final Path destDir;
    private final Map<String, String> options;
    private final Map<String, Object> attributes = new HashMap<>();

    public InstallContext(Path projectDir, Path destDir, Map<String, String> options) {
        this.projectDir = projectDir.toAbsolutePath().normalize();
        this.destDir = destDir.toAbsolutePath().normalize();
        this.options = new HashMap<>(options);
    }

    public Path getProjectDir() {
        return projectDir;
    }

    public Path getDestDir() {
        return destDir;
    }

    public String option(String key, String defaultValue) {
        return options.getOrDefault(key, defaultValue);
    }

    public Map<String, String> getOptions() {
        return Map.copyOf(options);
    }

    public void setAttribute(String key, Object value) {
        attributes.put(key, value);
    }

    @SuppressWarnings("unchecked")
    public <T> T getAttribute(String key, Class<T> type) {
        Object v = attributes.get(key);
        return v == null ? null : (T) v;
    }
}
