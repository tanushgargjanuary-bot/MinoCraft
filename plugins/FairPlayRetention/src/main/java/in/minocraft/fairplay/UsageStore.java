package in.minocraft.fairplay;

import java.io.*;
import java.nio.file.*;
import java.time.LocalDate;
import java.util.Properties;
import java.util.UUID;

final class UsageStore {
    private final Path file;
    private final Properties values = new Properties();
    UsageStore(Path file) { this.file = file; }

    synchronized void load() throws IOException {
        Files.createDirectories(file.getParent());
        if (Files.exists(file)) try (InputStream in = Files.newInputStream(file)) { values.load(in); }
    }
    synchronized long getSeconds(UUID id, LocalDate day) {
        try { return Long.parseLong(values.getProperty(day + "." + id, "0")); }
        catch (NumberFormatException ex) { return 0L; }
    }
    synchronized int getMinutes(UUID id, LocalDate day) {
        return (int)Math.min(Integer.MAX_VALUE, getSeconds(id, day) / 60L);
    }
    synchronized void ensureDay(UUID id, LocalDate day) { values.putIfAbsent(day + "." + id, "0"); }
    synchronized void addSeconds(UUID id, LocalDate day, long add) {
        String key = day + "." + id;
        long old = getSeconds(id, day), next;
        try { next = Math.addExact(old, add); } catch (ArithmeticException ex) { next = Long.MAX_VALUE; }
        values.setProperty(key, Long.toString(next));
    }
    synchronized void save() throws IOException {
        Files.createDirectories(file.getParent());
        Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
        try (OutputStream out = Files.newOutputStream(tmp)) { values.store(out, "FairPlayRetention daily ranked seconds"); }
        try { Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
        catch (AtomicMoveNotSupportedException ex) { Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING); }
    }
}
