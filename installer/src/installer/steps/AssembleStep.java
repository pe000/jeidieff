package installer.steps;

import installer.InstallContext;
import installer.Step;
import installer.util.Io;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

/**
 * Passo 3: "estrae" tutte le cartelle del progetto nella directory di
 * destinazione (src, lib, test, script, README, installer, ecc.), escludendo
 * .git, build, out, out-test, dist e la destinazione stessa; poi vi copia
 * le classi compilate in dest/classes.
 */
public class AssembleStep implements Step {

    private static final Set<String> EXCLUDED = Set.of(".git", "build", "out", "out-test", "dist");

    @Override
    public String name() {
        return "Estrazione cartelle del progetto in " + "<dest>";
    }

    @Override
    public int order() {
        return 30;
    }

    @Override
    public void execute(InstallContext ctx) throws Exception {
        Path project = ctx.getProjectDir();
        Path dest = ctx.getDestDir();
        Files.createDirectories(dest);
        Path classes = ctx.getAttribute("classesDir", Path.class);

        Io.copyTree(project, dest, p -> {
            Path abs = p.toAbsolutePath().normalize();
            if (abs.startsWith(dest)) {
                return true; // non copiare la destinazione dentro se stessa
            }
            Path rel = project.relativize(abs);
            return EXCLUDED.contains(rel.getNameCount() > 0 ? rel.getName(0).toString() : "");
        });

        if (classes != null && Files.isDirectory(classes)) {
            Io.copyTree(classes, dest.resolve("classes"), p -> false);
            System.out.println("   Classi copiate in " + dest.resolve("classes"));
        }
        System.out.println("   Cartelle estratte in " + dest);
    }
}
