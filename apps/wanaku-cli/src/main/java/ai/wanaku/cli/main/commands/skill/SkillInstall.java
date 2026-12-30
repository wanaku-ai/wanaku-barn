package ai.wanaku.cli.main.commands.skill;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryNotEmptyException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.jline.terminal.Terminal;
import ai.wanaku.cli.main.commands.BaseCommand;
import ai.wanaku.cli.main.support.WanakuPrinter;
import ai.wanaku.core.util.VersionHelper;
import picocli.CommandLine;

/** Installs bundled skills into an agent-specific or explicitly selected directory. */
@CommandLine.Command(
        name = "install",
        description = "Install bundled skills; existing skill directories are not overwritten")
public class SkillInstall extends BaseCommand {
    // Bundled skills link to this repository on main, in any of the GitHub URL forms.
    private static final Pattern MAIN_LINK =
            Pattern.compile("(https://(?:github\\.com/wanaku-ai/wanaku-barn/(?:blob|tree|raw)"
                    + "|raw\\.githubusercontent\\.com/wanaku-ai/wanaku-barn)/)(?:refs/heads/)?main/");

    // Not final so that tests can install as a release or as a pre-release build.
    String version = VersionHelper.VERSION;

    @CommandLine.Option(names = "--codex", description = "Install to ~/.codex/skills/")
    private boolean codex;

    @CommandLine.Option(names = "--claude", description = "Install to ~/.claude/skills/")
    private boolean claude;

    @CommandLine.Option(names = "--to", description = "Install to this directory (overrides agent flags)")
    private Path destination;

    // Files and directories created by this run, newest first. Guarded by this, as is rolledBack.
    private final Deque<Path> created = new ArrayDeque<>();
    private boolean rolledBack;

    /**
     * Copies the bundled skills to the selected destination without overwriting existing skills.
     *
     * @param terminal terminal provided by command execution
     * @param printer printer for installation status and error messages
     * @return the success exit code after installation, or the error exit code on failure
     */
    @Override
    public Integer doCall(Terminal terminal, WanakuPrinter printer) {
        if (destination == null && codex == claude) {
            printer.printErrorMessage("Specify --to or exactly one of --codex and --claude");
            return EXIT_ERROR;
        }

        Path target = destination != null
                ? destination
                : Path.of(System.getProperty("user.home"), codex ? ".codex" : ".claude", "skills");
        try {
            ClassLoader loader = Thread.currentThread().getContextClassLoader();
            if (loader == null) {
                loader = SkillInstall.class.getClassLoader();
            }
            List<String> resources;
            // An explicit index works in JARs and native images without filesystem scanning.
            try (InputStream index = openResource(loader, "skills/index.txt");
                    BufferedReader reader = new BufferedReader(new InputStreamReader(index, StandardCharsets.UTF_8))) {
                resources = reader.lines().filter(line -> !line.isBlank()).toList();
            }
            if (resources.isEmpty()) {
                throw new IOException("No bundled skills found");
            }
            // Check every skill before copying so an existing target cannot cause a partial install.
            Set<Path> existing = new LinkedHashSet<>();
            for (String resource : resources) {
                Path skillDirectory = target.resolve(Path.of(resource).getName(0));
                if (Files.exists(skillDirectory, LinkOption.NOFOLLOW_LINKS)) {
                    existing.add(skillDirectory);
                }
                try (InputStream ignored = openResource(loader, "skills/" + resource)) {
                    // Verify that the indexed resources are bundled before creating any files.
                }
            }
            if (!existing.isEmpty()) {
                // Report every directory: removing only the first would make the next attempt fail on the second.
                String directories =
                        existing.stream().map(path -> "'" + path + "'").collect(Collectors.joining(", "));
                printer.printErrorMessage(String.format(
                        "Skills already installed in: %s. Remove each listed directory to install the skills again, "
                                + "or use --to with another directory to install them somewhere else.",
                        directories));
                return EXIT_ERROR;
            }
            // Ctrl+C runs the shutdown hooks; after a completed install there is nothing to roll back.
            Runtime.getRuntime().addShutdownHook(new Thread(this::rollback));
            for (String resource : resources) {
                byte[] content;
                try (InputStream input = openResource(loader, "skills/" + resource)) {
                    content = input.readAllBytes();
                }
                if (resource.endsWith(".md")) {
                    content = render(new String(content, StandardCharsets.UTF_8), version)
                            .getBytes(StandardCharsets.UTF_8);
                }
                createFile(target.resolve(resource), content);
            }
            complete();
            printer.printSuccessMessage(String.format("Skills installed to '%s'", target));
            return EXIT_OK;
        } catch (IOException e) {
            printer.printErrorMessage(
                    "Failed to install skills: " + e.getMessage()
                            + ". Check the destination path and permissions; if bundled resources are missing, reinstall the CLI.");
            for (Path path : rollback()) {
                printer.printErrorMessage(
                        String.format("Could not remove '%s'; delete it before running the command again", path));
            }
            return EXIT_ERROR;
        }
    }

    private synchronized void createFile(Path file, byte[] content) throws IOException {
        checkNotRolledBack();
        createDirectories(file.getParent());
        // Record the file before writing, so that a partial write is rolled back too.
        Files.createFile(file);
        created.push(file);
        Files.write(file, content);
    }

    // Unlike Files.createDirectories, records which directories did not exist before.
    private void createDirectories(Path directory) throws IOException {
        if (directory == null || Files.isDirectory(directory)) {
            return;
        }
        createDirectories(directory.getParent());
        try {
            Files.createDirectory(directory);
            created.push(directory);
        } catch (FileAlreadyExistsException e) {
            if (!Files.isDirectory(directory)) {
                throw e;
            }
        }
    }

    private synchronized void complete() throws IOException {
        checkNotRolledBack();
        created.clear();
    }

    private void checkNotRolledBack() throws IOException {
        if (rolledBack) {
            throw new IOException("Installation interrupted");
        }
    }

    /**
     * Removes what this run created and stops it from creating more. Does nothing after a completed install.
     *
     * @return the paths that could not be removed
     */
    synchronized List<Path> rollback() {
        rolledBack = true;
        List<Path> remaining = new ArrayList<>();
        while (!created.isEmpty()) {
            Path path = created.pop();
            try {
                Files.deleteIfExists(path);
            } catch (DirectoryNotEmptyException ignored) {
                // Holds a file that is not ours, or one that is already reported.
            } catch (IOException e) {
                remaining.add(path);
            }
        }
        return remaining;
    }

    /**
     * Points the links to this repository at the Git ref that matches the CLI version: the release
     * tag for a stable version, {@code main} for a pre-release such as a snapshot.
     *
     * @param content the bundled skill text, with its repository links on {@code main}
     * @param version the CLI version
     * @return the text to install
     */
    static String render(String content, String version) {
        // A qualified version (-SNAPSHOT, -RC1, ...) has no documentation of its own.
        if (!version.matches("\\d+(\\.\\d+)*")) {
            return content;
        }
        // The tag name comes from .github/workflows/release.yml (-Dtag=wanaku-<version>).
        return MAIN_LINK.matcher(content).replaceAll("$1wanaku-" + version + "/");
    }

    private InputStream openResource(ClassLoader loader, String resource) throws IOException {
        InputStream input = loader.getResourceAsStream(resource);
        if (input == null) {
            throw new IOException("Bundled skill resource not found: " + resource);
        }
        return input;
    }
}
