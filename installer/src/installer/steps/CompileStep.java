package installer.steps;

import installer.InstallContext;
import installer.Step;
import installer.util.Io;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import javax.tools.JavaCompiler;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;

/**
 * Passo 2: compila tutti i sorgenti .java di <project>/src in
 * <project>/build/classes usando il compilatore Java della JVM corrente
 * (javax.tools, nessuna dipendenza esterna), con classpath = tutti i jar
 * di lib/. Copia anche le risorse non-Java (META-INF/services, ecc.).
 * L'output viene messo nell'attributo di contesto "classesDir".
 */
public class CompileStep implements Step {

    @Override
    public String name() {
        return "Compilazione sorgenti (src -> build/classes)";
    }

    @Override
    public int order() {
        return 20;
    }

    @Override
    public void execute(InstallContext ctx) throws Exception {
        if ("true".equals(ctx.option("skip-compile", "false"))) {
            System.out.println("   Compilazione saltata (--skip-compile)");
            return;
        }
        Path src = ctx.getProjectDir().resolve("src");
        List<Path> javaFiles = Io.findJavaFiles(src);
        if (javaFiles.isEmpty()) {
            throw new IllegalStateException("Nessun file .java in " + src);
        }
        Path classes = ctx.getProjectDir().resolve("build/classes");
        Files.createDirectories(classes);

        // classpath: tutti i jar di lib/
        Path lib = ctx.getProjectDir().resolve("lib");
        List<Path> jars = Io.listFiles(lib, n -> n.endsWith(".jar"));
        String classpath = jars.stream().map(Path::toString).collect(Collectors.joining(File.pathSeparator));

        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        if (compiler == null) {
            throw new IllegalStateException("Nessun compilatore Java disponibile (serve un JDK, non solo una JRE)");
        }
        try (StandardJavaFileManager fm = compiler.getStandardFileManager(null, null, java.nio.charset.StandardCharsets.UTF_8)) {
            List<File> units = javaFiles.stream().map(Path::toFile).toList();
            List<String> options = new ArrayList<>(List.of("-encoding", "UTF-8", "-d", classes.toString()));
            if (!classpath.isBlank()) {
                options.add("-cp");
                options.add(classpath);
            }
            boolean ok = compiler.getTask(null, fm, d -> System.err.println("   " + d), options, null,
                    fm.getJavaFileObjectsFromFiles(units)).call();
            if (!ok) {
                throw new IllegalStateException("Compilazione fallita");
            }
        }

        // copia le risorse (META-INF/services e altri file non .java)
        copyResources(src, classes);

        ctx.setAttribute("classesDir", classes);
        System.out.println("   Compilati " + javaFiles.size() + " file in " + classes);
    }

    private void copyResources(Path src, Path classes) throws Exception {
        try (var walk = Files.walk(src)) {
            for (Path p : walk.filter(Files::isRegularFile).filter(p -> !p.toString().endsWith(".java")).toList()) {
                Path target = classes.resolve(src.relativize(p).toString());
                Io.copy(p, target);
            }
        }
    }
}
