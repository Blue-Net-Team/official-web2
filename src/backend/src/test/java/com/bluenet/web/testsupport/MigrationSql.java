package com.bluenet.web.testsupport;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Resolves the single migration SQL directory independently of the test working
 * directory.
 */
public final class MigrationSql {
    private MigrationSql() {
    }

    public static String location() {
        return "filesystem:" + path();
    }

    public static Path path() {
        String configured = System.getenv("MIGRATION_SQL_PATH");
        if (configured != null && !configured.isBlank()) {
            return verified(Path.of(configured));
        }

        Path workingDirectory = Path.of("").toAbsolutePath();
        Path modulePath = workingDirectory.resolve("../migration/db").normalize();
        if (Files.isDirectory(modulePath)) {
            return modulePath;
        }
        return verified(workingDirectory.resolve("src/migration/db").normalize());
    }

    private static Path verified(Path path) {
        Path normalized = path.toAbsolutePath().normalize();
        if (!Files.isDirectory(normalized)) {
            throw new IllegalStateException(
                    "Migration SQL directory does not exist: " + normalized
                            + "; set MIGRATION_SQL_PATH explicitly");
        }
        return normalized;
    }
}
