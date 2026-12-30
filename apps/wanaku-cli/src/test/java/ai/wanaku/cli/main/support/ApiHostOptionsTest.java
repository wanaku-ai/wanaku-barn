package ai.wanaku.cli.main.support;

import java.util.List;
import ai.wanaku.cli.main.commands.configure.ConfigureClaudeCode;
import ai.wanaku.cli.main.commands.evaluators.Evaluators;
import ai.wanaku.cli.main.commands.forwards.Forwards;
import ai.wanaku.cli.main.commands.namespaces.Namespaces;
import ai.wanaku.cli.main.commands.prompts.Prompts;
import ai.wanaku.cli.main.commands.resources.Resources;
import ai.wanaku.cli.main.commands.tools.Tools;
import picocli.CommandLine;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ApiHostOptionsTest {

    @ParameterizedTest
    @ValueSource(
            classes = {Tools.class, Resources.class, Prompts.class, Forwards.class, Namespaces.class, Evaluators.class})
    void apiGroupsExposeTheHostWithItsDefault(Class<?> groupClass) throws Exception {
        CommandLine group = new CommandLine(groupClass.getDeclaredConstructor().newInstance());
        CommandLine.Model.OptionSpec host = group.getCommandSpec().findOption("--host");

        assertNotNull(host);
        assertEquals("http://localhost:8080", host.defaultValue());
        String usage = group.getUsageMessage();
        assertTrue(usage.contains("default: http://localhost:8080"), usage);
        assertNull(group.getCommandSpec().findOption("--direct-access"));
    }

    @Test
    void leafCommandsInheritTheHostFromTheirGroup() {
        CommandLine tools = new CommandLine(new Tools());
        CommandLine leaf = tools.getSubcommands().get("list");

        assertNotNull(leaf);
        assertNotNull(leaf.getCommandSpec().findOption("--host"));
        assertNull(leaf.getCommandSpec().findOption("--direct-access"));
        assertTrue(leaf.getUsageMessage().contains("default: http://localhost:8080"), leaf.getUsageMessage());
    }

    @Test
    void hostGivenBeforeOrAfterTheSubcommandReachesTheLeaf() {
        for (String[] args : List.of(
                new String[] {"--host", "https://wanaku.example.com", "list"},
                new String[] {"list", "--host", "https://wanaku.example.com"})) {
            CommandLine tools = new CommandLine(new Tools());
            tools.parseArgs(args);
            CommandLine leaf = tools.getSubcommands().get("list");

            assertEquals(
                    "https://wanaku.example.com",
                    ApiHostOptions.resolve(leaf.getCommandSpec()).host());
        }
    }

    @Test
    void configureHostStillShowsItsDefault() throws Exception {
        String usage = new CommandLine(new ConfigureClaudeCode()).getUsageMessage();

        assertTrue(usage.contains("default: localhost"), usage);
    }
}
