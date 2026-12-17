package installer.steps;

import installer.InstallContext;
import installer.Step;
import installer.util.Io;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Passo 1: risolve le dipendenze del progetto in lib/.
 * Per ogni jar atteso (da lib/jars/SHA256SUMS): se manca o lo sha non torna,
 * lo decodifica dai sorgenti base64 committati (jars/<nome>.jar.b64 oppure
 * jars/parts/<nome>.jar.b64.part-*), verifica lo sha256 e, in fallback,
 * lo scarica dagli URL elencati in lib/maven.urls.
 */
public class ResolveDependenciesStep implements Step {

    @Override
    public String name() {
        return "Risoluzione dipendenze (lib/)";
    }

    @Override
    public int order() {
        return 10;
    }

    @Override
    public void execute(InstallContext ctx) throws Exception {
        Path lib = ctx.getProjectDir().resolve("lib");
        Path sums = lib.resolve("jars/SHA256SUMS");
        if (!Files.isRegularFile(sums)) {
            System.out.println("   Nessun SHA256SUMS: salto (niente dipendenze da verificare)");
            return;
        }
        Map<String, String> expected = parseSums(sums);
        Map<String, String> urls = parseUrls(lib.resolve("maven.urls"));
        HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build();
        for (Map.Entry<String, String> e : expected.entrySet()) {
            String jarName = e.getKey();
            String sha = e.getValue();
            Path target = lib.resolve(jarName);
            if (Files.isRegularFile(target) && Io.sha256(target).equalsIgnoreCase(sha)) {
                System.out.println("   " + jarName + " gia' presente (sha ok)");
                continue;
            }
            if (decodeFromRepo(lib, jarName, target) && Io.sha256(target).equalsIgnoreCase(sha)) {
                System.out.println("   " + jarName + " decodificato da jars/ (sha ok)");
                continue;
            }
            String url = urls.get(jarName);
            if (url == null) {
                throw new IllegalStateException("Nessuna sorgente per " + jarName
                        + " (manca .b64 e URL in lib/maven.urls)");
            }
            System.out.println("   " + jarName + " download da " + url);
            HttpRequest req = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(60)).GET().build();
            byte[] body = http.send(req, HttpResponse.BodyHandlers.ofByteArray()).body();
            Files.write(target, body);
            if (!Io.sha256(target).equalsIgnoreCase(sha)) {
                throw new IllegalStateException("sha256 non corrispondente dopo il download di " + jarName);
            }
            System.out.println("   " + jarName + " scaricato (sha ok)");
        }
        ctx.setAttribute("libDir", lib);
    }

    /** Decodifica da jars/<name>.jar.b64 oppure dalla somma delle parti in jars/parts/. */
    private boolean decodeFromRepo(Path lib, String jarName, Path target) {
        try {
            Path whole = lib.resolve("jars/" + jarName + ".b64");
            if (Files.isRegularFile(whole)) {
                Io.decodeBase64ToFile(Io.readString(whole), target);
                return true;
            }
            Path partsDir = lib.resolve("jars/parts");
            List<Path> parts = Io.listFiles(partsDir, n -> n.startsWith(jarName + ".b64.part-"));
            if (parts.isEmpty()) {
                return false;
            }
            StringBuilder sb = new StringBuilder();
            for (Path p : parts) {
                sb.append(Io.readString(p));
            }
            Io.decodeBase64ToFile(sb.toString(), target);
            return true;
        } catch (Exception ex) {
            return false;
        }
    }

    private Map<String, String> parseSums(Path sums) throws Exception {
        Map<String, String> map = new LinkedHashMap<>();
        for (String line : Io.readString(sums).split("\n")) {
            String t = line.trim();
            if (t.isEmpty() || t.startsWith("#")) {
                continue;
            }
            String[] parts = t.split("\\s+", 2);
            if (parts.length == 2) {
                map.put(parts[1].trim(), parts[0].trim());
            }
        }
        return map;
    }

    private Map<String, String> parseUrls(Path urlsFile) throws Exception {
        Map<String, String> map = new LinkedHashMap<>();
        if (!Files.isRegularFile(urlsFile)) {
            return map;
        }
        for (String line : Io.readString(urlsFile).split("\n")) {
            String t = line.trim();
            if (t.isEmpty() || t.startsWith("#")) {
                continue;
            }
            String[] parts = t.split("\\s+", 2);
            if (parts.length == 2) {
                map.put(parts[0].trim(), parts[1].trim());
            }
        }
        return map;
    }
}
