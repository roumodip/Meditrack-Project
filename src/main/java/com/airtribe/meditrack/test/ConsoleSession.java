package com.airtribe.meditrack.test;

import com.airtribe.meditrack.Main;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Runs the real menu in a fresh JVM. Restarts share only this case's temporary directory.
 * Redirecting both input and output to files keeps large transcripts from blocking the process.
 */
final class ConsoleSession implements AutoCloseable {
    private final Path directory;
    private final Path input;
    private final Path output;
    final Path csv;

    ConsoleSession() throws IOException {
        directory = Files.createTempDirectory("meditrack-case-");
        input = directory.resolve("commands.txt");
        output = directory.resolve("console.txt");
        csv = directory.resolve("clinic.csv");
    }

    String run(Object... actions) throws Exception {
        return launch(false, 0, 0, actions);
    }

    String reject(int errors, Object... actions) throws Exception {
        return launch(false, 0, errors, actions);
    }

    String reload(Object... actions) throws Exception {
        return launch(true, 0, 0, actions);
    }

    String rejectLoad() throws Exception {
        return launch(true, 1, 0);
    }

    /** Each argument is a line or a group of lines. Exit and discard any unsaved changes. */
    private String launch(boolean reload, int expectedExit, int expectedErrors, Object... actions)
            throws Exception {
        StringBuilder commands = new StringBuilder();
        for (Object part : actions) {
            commands.append(part).append('\n');
        }
        commands.append("0\nn\n");
        Files.write(input, commands.toString().getBytes(StandardCharsets.UTF_8));
        String executable = java.io.File.separatorChar == '\\' ? "java.exe" : "java";
        Path java = Paths.get(System.getProperty("java.home"), "bin", executable);
        List<String> command = new ArrayList<>(Arrays.asList(java.toString(), "-Dfile.encoding=UTF-8",
                "-Dmeditrack.data=" + directory.toAbsolutePath(), "-cp", System.getProperty("java.class.path"),
                Main.class.getName()));
        if (reload) {
            command.add("--loadData");
        }
        Process process = new ProcessBuilder(command).redirectInput(input.toFile())
                .redirectErrorStream(true).redirectOutput(output.toFile()).start();
        try {
            if (!process.waitFor(20, TimeUnit.SECONDS)) {
                throw new AssertionError("Console did not terminate within 20 seconds");
            }
            String text = new String(Files.readAllBytes(output), StandardCharsets.UTF_8).replace("\r", "");
            if (process.exitValue() != expectedExit || text.contains("Exception in thread")
                    || text.contains("Input closed") || text.contains("Save failed.")
                    || occurrences(text, "Check input.") != expectedErrors
                    || (expectedExit == 0 && !text.contains("MediTrack | Clinic console"))) {
                throw new AssertionError("Unexpected console result (exit " + process.exitValue() + ")\n" + text);
            }
            return text;
        } finally {
            if (process.isAlive()) {
                process.destroyForcibly().waitFor();
            }
        }
    }

    static int occurrences(String text, String part) {
        int count = 0;
        int index = 0;
        while ((index = text.indexOf(part, index)) != -1) {
            count++;
            index += part.length();
        }
        return count;
    }

    /** Ignore earlier creation messages when verifying a subsequent list or search. */
    static String lastAction(String text) {
        int end = text.lastIndexOf("MediTrack | Clinic console");
        int start = text.lastIndexOf("Choice: ", end);
        if (start < 0) {
            throw new AssertionError("Missing menu response\n" + text);
        }
        return text.substring(start, end);
    }

    @Override
    public void close() throws IOException {
        Files.deleteIfExists(input);
        Files.deleteIfExists(output);
        Files.deleteIfExists(csv);
        Files.deleteIfExists(directory);
    }
}
