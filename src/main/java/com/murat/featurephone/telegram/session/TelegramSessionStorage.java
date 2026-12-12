package com.murat.featurephone.telegram.session;

import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.UUID;


@Component
public class TelegramSessionStorage {

    private final Path rootDirectory =
            Path.of("tdlib-data")
                    .toAbsolutePath()
                    .normalize();


    // Creation
    public Path prepareSessionDirectory(UUID sessionId)

            throws IOException {

        Objects.requireNonNull(sessionId);
        Path sessionDirectory =
                rootDirectory.resolve(sessionId.toString());
        Files.createDirectories(sessionDirectory);

        return sessionDirectory;

    }
    public Path prepareDatabaseDirectory(UUID sessionId)
            throws IOException {

        Path sessionDirectory =
                prepareSessionDirectory(sessionId);
        Path databaseDirectory =
                sessionDirectory.resolve("database");
        return Files.createDirectories(databaseDirectory);
    }

    public Path prepareFilesDirectory(UUID sessionId)
            throws IOException {
        Path sessionDirectory =
                prepareSessionDirectory(sessionId);
        Path filesDirectory =
                sessionDirectory.resolve("files");
        return Files.createDirectories(filesDirectory);
    }

    public Path requireSessionDirectory(UUID sessionId)
            throws IOException {

        Objects.requireNonNull(sessionId);

        Path sessionDirectory =
                rootDirectory.resolve(sessionId.toString());

        return requireDirectory(sessionDirectory);
    }

    private Path requireDirectory(Path directory)
            throws IOException {

        if (!Files.isDirectory(directory)) {
            throw new IOException(
                    "Required TDLib directory is unavailable: "
                            + directory
            );
        }

        return directory;
    }

    public Path requireDatabaseDirectory(UUID sessionId)
            throws IOException {

        Path sessionDirectory =
                requireSessionDirectory(sessionId);

        Path databaseDirectory =
                sessionDirectory.resolve("database");

        return requireDirectory(databaseDirectory);
    }

    public Path requireFilesDirectory(UUID sessionId)
            throws IOException {

        Path sessionDirectory =
                requireSessionDirectory(sessionId);

        Path filesDirectory =
                sessionDirectory.resolve("files");

        return requireDirectory(filesDirectory);
    }

    }
