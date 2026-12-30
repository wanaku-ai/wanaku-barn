package ai.wanaku.cli.main.commands.skill;

import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.regex.Pattern;
import org.jline.terminal.Terminal;
import ai.wanaku.cli.main.CliMain;
import ai.wanaku.cli.main.support.WanakuPrinter;
import ai.wanaku.core.util.VersionHelper;
import picocli.CommandLine;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

class SkillInstallTest {
    private static final List<String> SKILLS =
            List.of("wanaku-mcp-basics", "wanaku-operator", "wanaku-service-catalogs");

    private static final String REPOSITORY = "https://github.com/wanaku-ai/wanaku-barn/";
    private static final Pattern MAIN_REF = Pattern.compile("wanaku-barn/(?:\\w+/)?(?:refs/heads/)?main/");

    @TempDir
    Path tempDir;

    // A pre-release installs the bundled files unchanged, whatever version the build itself has.
    private String version = "1.2.3-SNAPSHOT";

    private String originalHome;
    private ClassLoader originalLoader;
    private final Terminal terminal = mock(Terminal.class);
    // Resource-isolation tests replace the TCCL, which Quarkus' default Mockito answer also uses.
    private final WanakuPrinter printer = mock(WanakuPrinter.class, invocation -> null);

    @BeforeEach
    void setUp() {
        originalHome = System.getProperty("user.home");
        originalLoader = Thread.currentThread().getContextClassLoader();
        System.setProperty("user.home", tempDir.toString());
    }

    @AfterEach
    void tearDown() {
        System.setProperty("user.home", originalHome);
        Thread.currentThread().setContextClassLoader(originalLoader);
    }

    @Test
    void registersInstallUnderSkill() {
        CommandLine root = new CommandLine(new CliMain());
        CommandLine.ParseResult result = root.parseArgs("skill", "install", "--codex");
        assertInstanceOf(
                SkillInstall.class,
                result.subcommand().subcommand().commandSpec().userObject());
    }

    @Test
    void indexDiscoversEveryPackagedSkillFile() throws Exception {
        List<String> indexed;
        try (InputStream index = originalLoader.getResourceAsStream("skills/index.txt")) {
            assertNotNull(index);
            indexed = new String(index.readAllBytes(), StandardCharsets.UTF_8)
                    .lines()
                    .filter(line -> !line.isBlank())
                    .sorted()
                    .toList();
        }
        Path resources = Path.of("src/main/resources/skills");
        try (var files = Files.walk(resources)) {
            List<String> actual = files.filter(Files::isRegularFile)
                    .map(resources::relativize)
                    .map(path -> path.toString().replace('\\', '/'))
                    .filter(path -> !path.equals("index.txt"))
                    .sorted()
                    .toList();
            assertEquals(actual, indexed);
        }
        assertEquals(SKILLS.stream().map(skill -> skill + "/SKILL.md").toList(), indexed);
        for (String resource : indexed) {
            try (InputStream input = originalLoader.getResourceAsStream("skills/" + resource)) {
                assertNotNull(input, resource);
                assertArrayEquals(Files.readAllBytes(resources.resolve(resource)), input.readAllBytes());
            }
        }
    }

    @Test
    void installsCodexSkills() throws Exception {
        assertEquals(0, install("--codex"));
        assertInstalled(tempDir.resolve(".codex/skills"));
        assertFalse(Files.exists(tempDir.resolve(".claude")));
    }

    @Test
    void installsClaudeSkills() throws Exception {
        assertEquals(0, install("--claude"));
        assertInstalled(tempDir.resolve(".claude/skills"));
        assertFalse(Files.exists(tempDir.resolve(".codex")));
    }

    @Test
    void installsCustomDestinationWithoutAgent() throws Exception {
        Path custom = tempDir.resolve("nested/custom/skills");
        assertEquals(0, install("--to", custom.toString()));
        assertInstalled(custom);
    }

    @Test
    void customDestinationOverridesEitherAndBothAgentFlags() throws Exception {
        for (String[] agents :
                List.of(new String[] {"--codex"}, new String[] {"--claude"}, new String[] {"--codex", "--claude"})) {
            Path custom = Files.createTempDirectory(tempDir, "custom");
            String[] args = new String[agents.length + 2];
            System.arraycopy(agents, 0, args, 0, agents.length);
            args[agents.length] = "--to";
            args[agents.length + 1] = custom.toString();
            assertEquals(0, install(args));
            assertInstalled(custom);
        }
        assertFalse(Files.exists(tempDir.resolve(".codex")));
        assertFalse(Files.exists(tempDir.resolve(".claude")));
    }

    @Test
    void rejectsMissingOrAmbiguousAgentWithoutDestination() {
        assertEquals(1, install());
        assertEquals(1, install("--codex", "--claude"));
        assertFalse(Files.exists(tempDir.resolve(".codex")));
        assertFalse(Files.exists(tempDir.resolve(".claude")));
        verify(printer, times(2)).printErrorMessage("Specify --to or exactly one of --codex and --claude");
    }

    @Test
    void refusesExistingSkillBeforeCopyingAndPreservesContents() throws Exception {
        Path existing = tempDir.resolve("wanaku-service-catalogs/SKILL.md");
        Files.createDirectories(existing.getParent());
        Files.writeString(existing, "local changes");
        assertEquals(1, install("--to", tempDir.toString()));
        assertEquals("local changes", Files.readString(existing));
        assertFalse(Files.exists(tempDir.resolve("wanaku-mcp-basics")));
        assertFalse(Files.exists(tempDir.resolve("wanaku-operator")));
        verify(printer)
                .printErrorMessage("Skills already installed in: '" + existing.getParent()
                        + "'. Remove each listed directory to install the skills again, "
                        + "or use --to with another directory to install them somewhere else.");
    }

    @Test
    void removingTheReportedDirectoriesAllowsReinstallingForAnAgent() throws Exception {
        for (String agent : List.of("claude", "codex")) {
            Path skills = tempDir.resolve("." + agent).resolve("skills");
            assertEquals(0, install("--" + agent));
            assertEquals(1, install("--" + agent));
            verify(printer)
                    .printErrorMessage(argThat(message -> message.contains("Remove each listed directory")
                            && SKILLS.stream().allMatch(skill -> message.contains("'" + skills.resolve(skill) + "'"))));
            for (String skill : SKILLS) {
                Files.delete(skills.resolve(skill).resolve("SKILL.md"));
                Files.delete(skills.resolve(skill));
            }
            assertEquals(0, install("--" + agent));
            assertInstalled(skills);
        }
    }

    @Test
    void preservesUnrelatedSkillsAndRefusesReinstallation() throws Exception {
        Path unrelated = tempDir.resolve("other/SKILL.md");
        Files.createDirectories(unrelated.getParent());
        Files.writeString(unrelated, "other skill");
        assertEquals(0, install("--to", tempDir.toString()));
        assertEquals("other skill", Files.readString(unrelated));
        assertEquals(1, install("--to", tempDir.toString()));
        assertInstalled(tempDir);
    }

    @Test
    void reportsInvalidDestination() throws Exception {
        Path file = tempDir.resolve("file");
        Files.writeString(file, "existing file");
        assertEquals(1, install("--to", file.toString()));
        assertEquals("existing file", Files.readString(file));
        verify(printer)
                .printErrorMessage(argThat(message -> message.startsWith("Failed to install skills:")
                        && message.contains("Check the destination path and permissions")));
    }

    @Test
    void rendersRepositoryLinksForStableVersionsOnly() {
        String raw = "https://raw.githubusercontent.com/wanaku-ai/wanaku-barn/";
        String template = "[doc](%1$sblob/%3$s/docs/cli/index.md) [dir](%1$stree/%3$s/docs/) [raw](%1$sraw/%3$s/a.yaml)"
                + " [schema](%2$s%3$s/a.yaml) [skill](../wanaku-operator/SKILL.md)"
                + " [other](https://github.com/wanaku-ai/wanaku/blob/main/README.md) `git checkout main/`";
        String bundled = String.format(template, REPOSITORY, raw, "main");

        assertEquals(String.format(template, REPOSITORY, raw, "wanaku-1.2.3"), SkillInstall.render(bundled, "1.2.3"));
        // The form that the Raw button of GitHub gives; a tag takes no refs/heads/ prefix.
        assertEquals(
                "[schema](" + raw + "wanaku-1.2.3/a.yaml)",
                SkillInstall.render("[schema](" + raw + "refs/heads/main/a.yaml)", "1.2.3"));
        for (String preRelease : List.of("1.2.3-SNAPSHOT", "1.2.3-RC1", "early-access")) {
            assertEquals(bundled, SkillInstall.render(bundled, preRelease), preRelease);
        }
    }

    @Test
    void stableInstallLinksEverySkillToTheReleaseTag() throws Exception {
        version = "1.2.3";
        Path custom = tempDir.resolve("nested/custom/skills");
        assertEquals(0, install("--to", custom.toString()));
        boolean linksToTag = false;
        for (String skill : SKILLS) {
            String installed = Files.readString(custom.resolve(skill + "/SKILL.md"));
            linksToTag |= installed.contains(REPOSITORY + "blob/wanaku-1.2.3/docs/");
            // No repository link may be left on main, in any URL form.
            assertFalse(MAIN_REF.matcher(installed).find(), skill);
            try (InputStream input = originalLoader.getResourceAsStream("skills/" + skill + "/SKILL.md")) {
                String bundled = new String(input.readAllBytes(), StandardCharsets.UTF_8);
                assertEquals(SkillInstall.render(bundled, "1.2.3"), installed, skill);
            }
        }
        assertTrue(linksToTag);
    }

    @Test
    void installsForTheBuildVersionByDefault() {
        assertEquals(VersionHelper.VERSION, new SkillInstall().version);
    }

    @Test
    void installsFromJarResources() throws Exception {
        Path jar = tempDir.resolve("skills.jar");
        try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(jar))) {
            addResource(output, "skills/index.txt");
            for (String skill : SKILLS) {
                addResource(output, "skills/" + skill + "/SKILL.md");
            }
        }
        try (URLClassLoader loader =
                new URLClassLoader(new java.net.URL[] {jar.toUri().toURL()}, null)) {
            Thread.currentThread().setContextClassLoader(loader);
            assertEquals(0, install("--codex"));
        }
        assertInstalled(tempDir.resolve(".codex/skills"));
    }

    @Test
    void missingBundledFileFailsBeforeCopying() throws Exception {
        try (URLClassLoader loader = new URLClassLoader(new java.net.URL[0], null) {
            @Override
            public InputStream getResourceAsStream(String name) {
                return name.equals("skills/index.txt") ? originalLoader.getResourceAsStream(name) : null;
            }
        }) {
            Thread.currentThread().setContextClassLoader(loader);
            assertEquals(1, install("--codex"));
        }
        assertFalse(Files.exists(tempDir.resolve(".codex")));
    }

    @Test
    void missingIndexFailsWithoutCreatingDestination() throws Exception {
        try (URLClassLoader loader = new URLClassLoader(new java.net.URL[0], null)) {
            Thread.currentThread().setContextClassLoader(loader);
            assertEquals(1, install("--claude"));
        }
        assertFalse(Files.exists(tempDir.resolve(".claude")));
    }

    @Test
    void failedCopyRemovesCreatedDirectoriesAndAllowsRetry() throws Exception {
        try (URLClassLoader loader = loaderRunningOnLastCopy(() -> {
            assertTrue(Files.exists(tempDir.resolve(".codex/skills/wanaku-operator/SKILL.md")));
            throw new IOException("disk full");
        })) {
            Thread.currentThread().setContextClassLoader(loader);
            assertEquals(1, install("--codex"));
        }
        assertFalse(Files.exists(tempDir.resolve(".codex")));
        verify(printer).printErrorMessage(argThat(message -> message.contains("disk full")));

        Thread.currentThread().setContextClassLoader(originalLoader);
        assertEquals(0, install("--codex"));
        assertInstalled(tempDir.resolve(".codex/skills"));
    }

    @Test
    void failedCopyPreservesExistingDestination() throws Exception {
        Path custom = Files.createDirectory(tempDir.resolve("custom"));
        Path unrelated = Files.createDirectory(custom.resolve("other")).resolve("SKILL.md");
        Files.writeString(unrelated, "other skill");
        try (URLClassLoader loader = loaderRunningOnLastCopy(() -> {
            throw new IOException("disk full");
        })) {
            Thread.currentThread().setContextClassLoader(loader);
            assertEquals(1, install("--to", custom.toString()));
        }
        assertEquals("other skill", Files.readString(unrelated));
        try (var entries = Files.list(custom)) {
            assertEquals(List.of(unrelated.getParent()), entries.toList());
        }
    }

    @Test
    void interruptedCopyRemovesCreatedDirectoriesAndStops() throws Exception {
        SkillInstall command = new SkillInstall();
        // The shutdown hook calls rollback() while the copy is still running.
        try (URLClassLoader loader = loaderRunningOnLastCopy(command::rollback)) {
            Thread.currentThread().setContextClassLoader(loader);
            assertEquals(1, install(command, "--codex"));
        }
        assertFalse(Files.exists(tempDir.resolve(".codex")));
    }

    @Test
    void rollbackAfterCompletedInstallKeepsSkills() throws Exception {
        SkillInstall command = new SkillInstall();
        assertEquals(0, install(command, "--codex"));
        assertEquals(List.of(), command.rollback());
        assertInstalled(tempDir.resolve(".codex/skills"));
    }

    /** Runs the action when the last skill is opened for the copy, after the check that opens it first. */
    private URLClassLoader loaderRunningOnLastCopy(Callable<?> action) {
        String last = "skills/" + SKILLS.get(SKILLS.size() - 1) + "/SKILL.md";
        return new URLClassLoader(new java.net.URL[0], null) {
            private int opened;

            @Override
            public InputStream getResourceAsStream(String name) {
                InputStream input = originalLoader.getResourceAsStream(name);
                if (!name.equals(last) || ++opened < 2) {
                    return input;
                }
                return new FilterInputStream(input) {
                    @Override
                    public byte[] readAllBytes() throws IOException {
                        try {
                            action.call();
                        } catch (IOException e) {
                            throw e;
                        } catch (Exception e) {
                            throw new IllegalStateException(e);
                        }
                        return super.readAllBytes();
                    }
                };
            }
        };
    }

    private int install(String... args) {
        return install(new SkillInstall(), args);
    }

    private int install(SkillInstall command, String... args) {
        command.version = version;
        new CommandLine(command).parseArgs(args);
        return command.doCall(terminal, printer);
    }

    private void assertInstalled(Path destination) throws IOException {
        for (String skill : SKILLS) {
            String resource = "skills/" + skill + "/SKILL.md";
            try (InputStream input = originalLoader.getResourceAsStream(resource)) {
                assertNotNull(input, resource);
                assertArrayEquals(input.readAllBytes(), Files.readAllBytes(destination.resolve(skill + "/SKILL.md")));
            }
        }
        assertFalse(Files.exists(destination.resolve("index.txt")));
    }

    private void addResource(JarOutputStream output, String resource) throws IOException {
        output.putNextEntry(new JarEntry(resource));
        try (InputStream input = originalLoader.getResourceAsStream(resource)) {
            assertNotNull(input, resource);
            input.transferTo(output);
        }
        output.closeEntry();
    }
}
