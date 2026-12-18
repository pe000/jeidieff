package installer.steps;

import installer.InstallContext;
import installer.Step;
import installer.util.Io;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;

/**
 * Passo 4: genera gli script di avvio (run.sh / run.bat) nella directory di
 * destinazione, con la classe main configurabile (opzione --main-class).
 */
public class LauncherStep implements Step {

    @Override
    public String name() {
        return "Generazione launcher (run.sh / run.bat)";
    }

    @Override
    public int order() {
        return 40;
    }

    @Override
    public void execute(InstallContext ctx) throws Exception {
        Path dest = ctx.getDestDir();
        String mainClass = ctx.option("main-class", "pdfreader.Main");

        Path runSh = dest.resolve("run.sh");
        Io.writeString(runSh, "#!/bin/bash\n"
                + "# Avvia l'applicazione installata\n"
                + "cd \"$(dirname \"$0\")\"\n"
                + "exec java -Xmx512m -cp \"classes:lib/*\" " + mainClass + " \"$@\"\n");
        try {
            Files.setPosixFilePermissions(runSh, PosixFilePermissions.fromString("rwxr-xr-x"));
        } catch (UnsupportedOperationException ignored) {
            // Windows: il bit eseguibile non esiste
        }

        Io.writeString(dest.resolve("run.bat"),
                "@echo off\r\n"
                + "cd /d \"%~dp0\"\r\n"
                + "java -Xmx512m -cp \"classes;lib/*\" " + mainClass + " %*\r\n");

        // file impostazioni.toml con i default, nella radice del programma installato
        // (scritto a mano: l'installer non dipende dalle classi del programma)
        Path toml = dest.resolve("impostazioni.toml");
        if (!Files.exists(toml)) {
            Io.writeString(toml,
                    "# impostazioni lecteur-pdf\n"
                    + "tema = \"classica\"\n"
                    + "velocita_rotella = 3\n"
                    + "scorrimento_continuo = true\n"
                    + "cache_pagine_mb = 64\n"
                    + "qualita_render = \"media\"\n"
                    + "\n[shortcut]\n");
            System.out.println("   Scritto " + toml.getFileName() + " (impostazioni di default)");
        }

        System.out.println("   Scritti " + runSh.getFileName() + " e run.bat (main: " + mainClass + ")");
    }
}
