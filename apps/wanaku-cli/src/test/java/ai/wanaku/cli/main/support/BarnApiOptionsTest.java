package ai.wanaku.cli.main.support;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import ai.wanaku.cli.main.commands.backup.Backup;
import ai.wanaku.cli.main.commands.backup.BackupExport;
import ai.wanaku.cli.main.commands.backup.BackupImport;
import ai.wanaku.cli.main.commands.datastores.DataStores;
import ai.wanaku.cli.main.commands.datastores.DataStoresAdd;
import ai.wanaku.cli.main.commands.datastores.DataStoresGet;
import ai.wanaku.cli.main.commands.datastores.DataStoresLabelAdd;
import ai.wanaku.cli.main.commands.datastores.DataStoresLabelRemove;
import ai.wanaku.cli.main.commands.datastores.DataStoresList;
import ai.wanaku.cli.main.commands.datastores.DataStoresRemove;
import ai.wanaku.cli.main.commands.service.Service;
import ai.wanaku.cli.main.commands.service.ServiceCatalogList;
import ai.wanaku.cli.main.commands.service.ServiceCatalogRemove;
import ai.wanaku.cli.main.commands.service.ServiceDeploy;
import ai.wanaku.cli.main.commands.service.ServiceInstructions;
import ai.wanaku.cli.main.commands.service.ServiceRemoved;
import ai.wanaku.cli.main.commands.service.ServiceRestore;
import ai.wanaku.cli.main.commands.service.ServiceTemplateInstantiate;
import ai.wanaku.cli.main.commands.service.ServiceTemplateList;
import ai.wanaku.cli.main.commands.service.ServiceValidate;
import ai.wanaku.cli.main.commands.service.ServiceVersionsDownload;
import ai.wanaku.cli.main.commands.service.ServiceVersionsList;
import ai.wanaku.cli.main.commands.service.ServiceVersionsRestore;
import ai.wanaku.cli.main.commands.tools.Tools;
import picocli.CommandLine;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The Barn commands reach Barn through the Wanaku plugin proxy unless --direct-access is set (#346). */
class BarnApiOptionsTest {

    @Test
    void defaultsToTheWanakuPluginProxy() {
        assertEquals("http://localhost:8080/api/plugins/wanaku-barn/wanaku-barn-api", parse().baseUri());
    }

    @Test
    void appendsThePluginPathToTheHost() {
        assertEquals(
                "https://wanaku.example.com/api/plugins/wanaku-barn/wanaku-barn-api",
                parse("--host", "https://wanaku.example.com/").baseUri());
    }

    @Test
    void directAccessCallsBarnAtTheHost() {
        assertEquals(
                "http://localhost:8180",
                parse("--host", "http://localhost:8180", "--direct-access").baseUri());
    }

    @ParameterizedTest
    @ValueSource(
            classes = {
                BackupExport.class,
                BackupImport.class,
                DataStoresAdd.class,
                DataStoresGet.class,
                DataStoresLabelAdd.class,
                DataStoresLabelRemove.class,
                DataStoresList.class,
                DataStoresRemove.class,
                ServiceCatalogList.class,
                ServiceCatalogRemove.class,
                ServiceDeploy.class,
                ServiceInstructions.class,
                ServiceRemoved.class,
                ServiceRestore.class,
                ServiceTemplateInstantiate.class,
                ServiceTemplateList.class,
                ServiceValidate.class,
                ServiceVersionsDownload.class,
                ServiceVersionsList.class,
                ServiceVersionsRestore.class
            })
    void barnCommandsInheritTheBarnOptions(Class<?> command) {
        CommandLine leaf = barnCommands().get(command);
        assertNotNull(leaf, "Barn command not found in the command tree: " + command.getName());
        assertEquals(
                "http://localhost:8080",
                leaf.getCommandSpec().findOption("--host").defaultValue());
        assertNotNull(leaf.getCommandSpec().findOption("--direct-access"));
        assertTrue(leaf.getUsageMessage().contains("http://localhost:8080"), leaf.getUsageMessage());
    }

    @Test
    void optionsParsedBeforeOrAfterTheSubcommandReachTheLeaf() {
        for (String[] args : List.of(
                new String[] {"--host", "https://wanaku.example.com", "--direct-access", "catalog", "list"},
                new String[] {"catalog", "list", "--host", "https://wanaku.example.com", "--direct-access"})) {
            CommandLine service = new CommandLine(new Service());
            service.parseArgs(args);
            CommandLine leaf =
                    service.getSubcommands().get("catalog").getSubcommands().get("list");

            assertEquals(
                    "https://wanaku.example.com",
                    BarnApiOptions.resolve(leaf.getCommandSpec()).baseUri());
        }
    }

    @Test
    void hostFromAnApiHostProviderIsPreservedInBarnOptionsResolve() {
        CommandLine tools = new CommandLine(new Tools());
        tools.parseArgs("--host", "https://wanaku.example.com", "list");
        CommandLine leaf = tools.getSubcommands().get("list");

        BarnApiOptions options = BarnApiOptions.resolve(leaf.getCommandSpec());

        assertEquals("https://wanaku.example.com/api/plugins/wanaku-barn/wanaku-barn-api", options.baseUri());
    }

    @Test
    void helpShowsTheHostDefaultAndDirectAccessOnTheBarnGroups() {
        for (CommandLine group : List.of(
                new CommandLine(new Service()), new CommandLine(new DataStores()), new CommandLine(new Backup()))) {
            String usage = group.getUsageMessage();
            assertTrue(usage.contains("default: http://localhost:8080"), usage);
            assertTrue(usage.contains("--direct-access"), usage);
        }
    }

    private static Map<Class<?>, CommandLine> barnCommands() {
        Map<Class<?>, CommandLine> commands = new HashMap<>();
        collect(new CommandLine(new Service()), commands);
        collect(new CommandLine(new DataStores()), commands);
        collect(new CommandLine(new Backup()), commands);
        return commands;
    }

    private static void collect(CommandLine command, Map<Class<?>, CommandLine> commands) {
        commands.put(command.getCommand().getClass(), command);
        List<CommandLine> subcommands = new ArrayList<>(command.getSubcommands().values());
        for (CommandLine subcommand : subcommands) {
            collect(subcommand, commands);
        }
    }

    private static BarnApiOptions parse(String... args) {
        BarnApiOptions options = new BarnApiOptions();
        new CommandLine(options).parseArgs(args);
        return options;
    }
}
