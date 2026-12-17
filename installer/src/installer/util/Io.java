package installer.util;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;

/** Utility di I/O: copia alberi di directory, sha256, base64. */
public final class Io {

    private Io() {
    }

    /** Copia ricorsivamente src in dst, saltando i percorsi che soddisfano exclude. */
    public static void copyTree(Path src, Path dst, Predicate<Path> exclude) throws IOException {
        if (!Files.exists(src)) {
            return;
        }
        Files.walkFileTree(src, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) throws IOException {
                if (exclude.test(dir)) {
                    return FileVisitResult.SKIP_SUBTREE;
                }
                Files.createDirectories(dst.resolve(src.relativize(dir).toString()));
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                if (!exclude.test(file)) {
                    Path target = dst.resolve(src.relativize(file).toString());
                    Files.createDirectories(target.getParent());
                    Files.copy(file, target, StandardCopyOption.REPLACE_EXISTING);
                }
                return FileVisitResult.CONTINUE;
            }
        });
    }

    /** sha256 esadecimale di un file. */
    public static String sha256(Path file) throws IOException {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            try (InputStream in = Files.newInputStream(file)) {
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) {
                    md.update(buf, 0, n);
                }
            }
            return HexFormat.of().formatHex(md.digest());
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IOException(e);
        }
    }

    /** Decodifica base64 (tollera i newline) e scrive su file. */
    public static void decodeBase64ToFile(String base64, Path target) throws IOException {
        byte[] bytes = Base64.getMimeDecoder().decode(base64);
        Files.createDirectories(target.getParent());
        Files.write(target, bytes);
    }

    /** Legge un file di testo come stringa. */
    public static String readString(Path file) throws IOException {
        return Files.readString(file);
    }

    /** Scrive una stringa su file (UTF-8). */
    public static void writeString(Path file, String content) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, content);
    }

    /** Elenca i file regolari dentro dir che soddisfano il filtro nome. */
    public static List<Path> listFiles(Path dir, Predicate<String> nameFilter) throws IOException {
        List<Path> out = new ArrayList<>();
        if (!Files.isDirectory(dir)) {
            return out;
        }
        try (Stream<Path> s = Files.list(dir)) {
            s.filter(Files::isRegularFile).filter(p -> nameFilter.test(p.getFileName().toString())).forEach(out::add);
        }
        out.sort(null);
        return out;
    }

    /** Trova ricorsivamente i file .java sotto root. */
    public static List<Path> findJavaFiles(Path root) throws IOException {
        List<Path> out = new ArrayList<>();
        try (Stream<Path> s = Files.walk(root)) {
            s.filter(Files::isRegularFile).filter(p -> p.toString().endsWith(".java")).forEach(out::add);
        }
        out.sort(null);
        return out;
    }

    /** Copia un file (con sovrascrittura). */
    public static void copy(Path from, Path to) throws IOException {
        Files.createDirectories(to.getParent());
        try (InputStream in = Files.newInputStream(from); OutputStream out = Files.newOutputStream(to)) {
            in.transferTo(out);
        }
    }
}
