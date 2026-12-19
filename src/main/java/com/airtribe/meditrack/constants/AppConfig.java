package com.airtribe.meditrack.constants;

import java.nio.file.Path;
import java.nio.file.Paths;

/** Lazy application-wide configuration. Clinic records and counters are session-local. */
public final class AppConfig {
    private final Path dataFile;

    private AppConfig() {
        String directory = System.getProperty("meditrack.data");
        dataFile = directory == null ? Constants.DATA_FILE
                : Paths.get(directory).resolve(Constants.DATA_FILE.getFileName());
    }

    private static final class Holder {
        private static final AppConfig INSTANCE = new AppConfig();
    }

    public static AppConfig getInstance() {
        return Holder.INSTANCE;
    }

    public Path getDataFile() {
        return dataFile;
    }
}
