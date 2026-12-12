package com.murat.featurephone.telegram;


import com.murat.featurephone.telegram.session.TelegramSessionStorage;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Path;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class TelegramClientFactory {

    private final TelegramProperties properties;
    private final ApplicationEventPublisher eventPublisher;
    private final TelegramSessionStorage sessionStorage;


    public TelegramTdClient createClient(UUID sessionId) throws IOException {

        Path databaseDirectory = sessionStorage.prepareDatabaseDirectory(sessionId);

        Path filesDirectory = sessionStorage.prepareFilesDirectory(sessionId);


        return new TelegramTdClient(
                properties,
                eventPublisher,
                sessionId,
                databaseDirectory,
                filesDirectory
        );
    }

    public TelegramTdClient restoreClient(UUID sessionId)
            throws IOException {

        Path databaseDirectory =
                sessionStorage.requireDatabaseDirectory(sessionId);

        Path filesDirectory =
                sessionStorage.requireFilesDirectory(sessionId);

        return buildClient(
                sessionId,
                databaseDirectory,
                filesDirectory
        );
    }

    private TelegramTdClient buildClient(
            UUID sessionId,
            Path databaseDirectory,
            Path filesDirectory
    ) {

        return new TelegramTdClient(
                properties,
                eventPublisher,
                sessionId,
                databaseDirectory,
                filesDirectory
        );
    }
}
