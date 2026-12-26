package vn.hutech.fooddelivery.common;

import org.springframework.core.env.Environment;
import java.io.IOException;
import java.nio.file.*;

/** Shared by all processes in a local acceptance session. Never refund an uncertain call. */
public final class LocalVietmapBudget {
    public enum Kind {
        PLACE(20), REVERSE(10), ROUTE(5);
        final int limit;
        Kind(int limit) { this.limit = limit; }
    }

    private final Path directory;

    public LocalVietmapBudget(Environment env) {
        String root = env.getProperty("LOCAL_VIETMAP_BUDGET_DIR", "");
        directory = root.isBlank() ? null : Path.of(root);
    }

    public boolean acquire(Kind kind) {
        if (directory == null || !directory.isAbsolute() ||
                !Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS)) return false;
        for (int i = 1; i <= kind.limit; i++) {
            try {
                Files.createFile(directory.resolve(kind.name() + "." + i));
                return true;
            } catch (FileAlreadyExistsException used) {
                // Another request has this slot.
            } catch (IOException | SecurityException error) {
                return false;
            }
        }
        return false;
    }
}
