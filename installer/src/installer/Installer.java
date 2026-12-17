package installer;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.ServiceLoader;

/**
 * Motore dell'installer: carica gli Step via ServiceLoader, li ordina per
 * priorita' e li esegue sul InstallContext. Estensibile: nuovi passi =
 * nuove classi in META-INF/services/installer.Step, nessuna modifica qui.
 */
public class Installer {

    /** Carica gli step dichiarati in META-INF/services/installer.Step. */
    public static List<Step> loadSteps() {
        List<Step> steps = new ArrayList<>();
        ServiceLoader.load(Step.class).forEach(steps::add);
        steps.sort(Comparator.comparingInt(Step::order).thenComparing(Step::name));
        return steps;
    }

    /**
     * Esegue l'installazione completa.
     *
     * @param projectDir directory radice del progetto da installare
     * @param destDir    directory di destinazione (verra' creata)
     * @param options    opzioni (main-class, ecc.)
     * @return la directory di destinazione
     */
    public Path run(Path projectDir, Path destDir, Map<String, String> options) throws Exception {
        if (!projectDir.toAbsolutePath().normalize().equals(projectDir.toAbsolutePath().normalize())) {
            throw new IllegalArgumentException("projectDir non valida");
        }
        InstallContext context = new InstallContext(projectDir, destDir, options);
        List<Step> steps = loadSteps();
        if (steps.isEmpty()) {
            throw new IllegalStateException("Nessuno step registrato: controlla META-INF/services/installer.Step");
        }
        System.out.println("== Installazione di " + context.getProjectDir() + " in " + context.getDestDir());
        for (Step step : steps) {
            System.out.println("== [" + step.order() + "] " + step.name() + " ...");
            long t0 = System.currentTimeMillis();
            step.execute(context);
            System.out.println("   OK (" + (System.currentTimeMillis() - t0) + " ms)");
        }
        System.out.println("== Installazione completata in " + context.getDestDir());
        return context.getDestDir();
    }
}
