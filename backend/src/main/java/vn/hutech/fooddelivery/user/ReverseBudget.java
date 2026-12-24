package vn.hutech.fooddelivery.user;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Clock;
import java.time.Instant;

import static java.nio.file.StandardOpenOption.*;

/**
 * One pre-provisioned, persistent file for all production replicas on the same host.
 * Header: FE-REVERSE-1 or FE-PLACES-1 followed by <already charged outside this file> <campaign cap> <expiry epoch seconds>.
 * Never create, reset or refund a reservation. Only timestamps are stored.
 */
final class ReverseBudget {
    private final Path file;
    private final Clock clock;

    private final String magic;
    private final int maximum;

    ReverseBudget(Path file, Clock clock) {
        this(file, clock, "FE-REVERSE-1", 100);
    }

    static ReverseBudget places(Path file, Clock clock) {
        return new ReverseBudget(file, clock, "FE-PLACES-1", 6);
    }

    private ReverseBudget(Path file, Clock clock, String magic, int maximum) {
        this.magic = magic;
        this.maximum = maximum;
        this.file = file;
        this.clock = clock;
    }

    boolean acquire() {
        if (!file.isAbsolute() || !Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) return false;
        try (FileChannel channel = FileChannel.open(file, READ, WRITE, LinkOption.NOFOLLOW_LINKS);
             var lock = channel.tryLock()) {
            if (lock == null || channel.size() > 4096) return false;
            ByteBuffer data = ByteBuffer.allocate((int) channel.size());
            while (data.hasRemaining()) if (channel.read(data) <= 0) return false;
            String log = StandardCharsets.US_ASCII.decode(data.flip()).toString();
            if (!log.endsWith("\n")) return false;
            String[] lines = log.substring(0, log.length() - 1).split("\n", -1);
            String[] header = lines[0].split(" ", -1);
            if (header.length != 4 || !header[0].equals(magic)) return false;
            int prior = Integer.parseInt(header[1]);
            int cap = Integer.parseInt(header[2]);
            Instant now = clock.instant();
            if (prior < 0 || cap < 1 || cap > maximum || prior >= cap || lines.length - 1 >= cap - prior
                    || now.getEpochSecond() >= Long.parseLong(header[3])) return false;
            int recent = 0;
            long last = 0;
            for (int i = 1; i < lines.length; i++) {
                long millis = Long.parseLong(lines[i]);
                if (millis <= 0 || millis < last || millis > now.toEpochMilli()) return false;
                if (millis >= now.toEpochMilli() - 60_000) recent++;
                last = millis;
            }
            if (recent >= 10) return false;
            ByteBuffer row = StandardCharsets.US_ASCII.encode(now.toEpochMilli() + "\n");
            while (row.hasRemaining()) if (channel.write(row) <= 0) return false;
            channel.force(true);
            return true;
        } catch (IOException | NumberFormatException | java.nio.channels.OverlappingFileLockException ex) {
            return false;
        }
    }
}
