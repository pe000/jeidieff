package installer;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Test end-to-end dell'installer: esegue una vera installazione del progetto
 * in una directory temporanea e verifica che step, classi, jar, risorse e
 * launcher siano tutti al loro posto.
 */
public class InstallerTest {

    public static void main(String[] args) throws Exception {
        Path project = Path.of(args.length > 0 ? args[0] : "..").toAbsolutePath().normalize();
        check(Files.isDirectory(project.resolve("src")), "project dir valida: " + project);

        // 1) gli step si caricano via ServiceLoader, ordinati e con nome univoco
        List<Step> steps = Installer.loadSteps();
        check(steps.size() == 4, "caricati 4 step, trovati " + steps.size());
        Set<String> names = new HashSet<>();
        for (int i = 0; i < steps.size(); i++) {
            check(names.add(steps.get(i).name()), "nome step univoco: " + steps.get(i).name());
            if (i > 0) {
                check(steps.get(i).order() >= steps.get(i - 1).order(), "ordine crescente degli step");
            }
        }

        // 2) installazione vera in una directory temporanea
        Path dest = Files.createTempDirectory("installer-test-dest");
        try {
            new Installer().run(project, dest, Map.of("main-class", "pdfreader.Main"));

            // classi compilate
            check(Files.isRegularFile(dest.resolve("classes/pdfreader/Main.class")), "Main.class presente");
            check(Files.isRegularFile(dest.resolve("classes/pdfreader/core/Feature.class")), "Feature.class presente");
            check(Files.isRegularFile(dest.resolve("classes/META-INF/services/pdfreader.core.Feature")),
                    "risorsa META-INF copiata");

            // cartelle del progetto estratte
            check(Files.isDirectory(dest.resolve("src/pdfreader/core")), "cartella src estratta");
            check(Files.isRegularFile(dest.resolve("lib/jars/SHA256SUMS")), "cartella lib estratta");
            check(Files.isRegularFile(dest.resolve("README.md")), "README estratto");

            // dipendenze decodificate e verificate
            check(Files.isRegularFile(dest.resolve("lib/pdfbox-3.0.3.jar")), "jar pdfbox presente");
            String sha = installer.util.Io.sha256(dest.resolve("lib/pdfbox-3.0.3.jar"));
            String expected = shaOf(project.resolve("lib/jars/SHA256SUMS"), "pdfbox-3.0.3.jar");
            check(sha.equalsIgnoreCase(expected), "sha256 pdfbox corretto");

            // launcher generati
            check(Files.isRegularFile(dest.resolve("run.sh")), "run.sh generato");
            check(Files.isRegularFile(dest.resolve("run.bat")), "run.bat generato");
            String runSh = installer.util.Io.readString(dest.resolve("run.sh"));
            check(runSh.contains("pdfreader.Main"), "run.sh punta alla main class");

            // niente cartelle di build dentro la destinazione
            check(!Files.exists(dest.resolve("build")), "build/ esclusa dalla destinazione");
            check(!Files.exists(dest.resolve("out")), "out/ esclusa dalla destinazione");
        } finally {
            deleteTree(dest);
        }

        System.out.println("TUTTI I TEST INSTALLER SUPERATI");
    }

    private static String shaOf(Path sums, String jarName) throws Exception {
        for (String line : Files.readAllLines(sums)) {
            String t = line.trim();
            if (t.endsWith(jarName)) {
                return t.split("\\s+")[0];
            }
        }
        throw new AssertionError("sha non trovata per " + jarName);
    }

    private static void deleteTree(Path root) throws Exception {
        if (!Files.exists(root)) {
            return;
        }
        try (var walk = Files.walk(root)) {
            walk.sorted(java.util.Comparator.reverseOrder()).forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (Exception ignored) {
                }
            });
        }
    }

    private static void check(boolean cond, String what) {
        if (!cond) {
            throw new AssertionError("FALLITO: " + what);
        }
        System.out.println("OK: " + what);
    }
}
