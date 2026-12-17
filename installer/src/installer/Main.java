package installer;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;

/**
 * Entry point dell'installer (indipendente dal programma installato).
 *
 * Uso:
 *   java installer.Main [--project DIR] [--dest DIR] [--main-class CLASSE] [--skip-compile]
 *
 * Default: --project = directory corrente, --dest = <project>/dist/lettore-pdf,
 * --main-class = pdfreader.Main
 */
public class Main {

    public static void main(String[] args) throws Exception {
        Map<String, String> options = new HashMap<>();
        Path project = Paths.get("").toAbsolutePath();
        Path dest = null;
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--project" -> project = Paths.get(args[++i]);
                case "--dest" -> dest = Paths.get(args[++i]);
                case "--main-class" -> options.put("main-class", args[++i]);
                case "--skip-compile" -> options.put("skip-compile", "true");
                case "--help", "-h" -> {
                    System.out.println("Uso: java installer.Main [--project DIR] [--dest DIR] [--main-class CLASSE] [--skip-compile]");
                    return;
                }
                default -> {
                    System.err.println("Opzione sconosciuta: " + args[i]);
                    System.exit(2);
                }
            }
        }
        if (dest == null) {
            dest = project.resolve("dist/lettore-pdf");
        }
        if (!options.containsKey("main-class")) {
            options.put("main-class", "pdfreader.Main");
        }
        new Installer().run(project, dest, options);
    }
}
