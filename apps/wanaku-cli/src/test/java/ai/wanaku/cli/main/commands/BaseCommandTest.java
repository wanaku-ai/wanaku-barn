package ai.wanaku.cli.main.commands;

import javax.net.ssl.SSLContext;

import java.net.http.HttpClient;
import org.jline.terminal.Terminal;
import ai.wanaku.cli.main.support.WanakuPrinter;
import picocli.CommandLine;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BaseCommandTest {

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void authenticationOptionsPreserveTokenOverride(boolean noAuth) {
        TestCommand command = new TestCommand();
        new CommandLine(command).parseArgs(noAuth ? new String[] {"--no-auth"} : new String[] {"--token", " token\n"});
        assertEquals(noAuth, command.isNoAuth());
        assertEquals(noAuth ? null : "token", command.getAuthTokenOverride());
    }

    /** Minimal concrete subclass used to exercise {@link BaseCommand} behaviour. */
    private static class TestCommand extends BaseCommand {
        @Override
        public Integer doCall(Terminal terminal, WanakuPrinter printer) {
            return EXIT_OK;
        }

        HttpClient buildHttpClient(boolean insecureFlag) {
            this.insecure = insecureFlag;
            return createHttpClient();
        }
    }

    // ---- --insecure flag tests ----

    @Test
    void createHttpClientWithInsecureFlag() throws Exception {
        TestCommand cmd = new TestCommand();

        HttpClient client = cmd.buildHttpClient(true);

        // A custom SSLContext must have been set — it must differ from the JVM default.
        assertNotSame(
                SSLContext.getDefault(), client.sslContext(), "Expected a custom SSLContext when --insecure is set");

        // InsecureSSLHelper.createInsecureSSLParameters() sets endpointIdentificationAlgorithm to null,
        // which disables hostname verification in java.net.http.HttpClient.
        assertNull(
                client.sslParameters().getEndpointIdentificationAlgorithm(),
                "Expected hostname verification to be disabled (endpointIdentificationAlgorithm == null)");
    }

    @Test
    void createHttpClientWithoutInsecureFlag() throws Exception {
        TestCommand cmd = new TestCommand();

        HttpClient client = cmd.buildHttpClient(false);

        // When --insecure is not set the builder must not override the JVM default SSLContext.
        assertSame(
                SSLContext.getDefault(),
                client.sslContext(),
                "Expected the JVM default SSLContext when --insecure is not set");
    }

    @Test
    void noAuthGivenBeforeSubcommandIsVisibleToLeaf() {
        RootCommand root = new RootCommand();
        CommandLine commandLine = new CommandLine(root);
        commandLine.parseArgs("--no-auth", "leaf");
        CommandLine leaf = commandLine.getSubcommands().get("leaf");

        assertTrue(((BaseCommand) leaf.getCommand()).isNoAuth());
    }

    @Test
    void tokenGivenBeforeSubcommandIsVisibleToLeaf() {
        RootCommand root = new RootCommand();
        CommandLine commandLine = new CommandLine(root);
        commandLine.parseArgs("--token", " secret ", "leaf");
        CommandLine leaf = commandLine.getSubcommands().get("leaf");

        assertEquals("secret", ((BaseCommand) leaf.getCommand()).getAuthTokenOverride());
    }

    @Test
    void insecureGivenBeforeSubcommandIsVisibleToLeaf() {
        RootCommand root = new RootCommand();
        CommandLine commandLine = new CommandLine(root);
        commandLine.parseArgs("--insecure", "leaf");
        CommandLine leaf = commandLine.getSubcommands().get("leaf");

        assertTrue(((BaseCommand) leaf.getCommand()).getInsecure());
    }

    @Test
    void tokenAndPlainSplitAcrossGroupAndLeafAreBothVisible() {
        RootCommand root = new RootCommand();
        CommandLine commandLine = new CommandLine(root);
        commandLine.parseArgs("--token", "secret", "leaf", "--plain");
        CommandLine leaf = commandLine.getSubcommands().get("leaf");

        BaseCommand leafCommand = (BaseCommand) leaf.getCommand();
        assertEquals("secret", leafCommand.getAuthTokenOverride());
        assertTrue(leafCommand.getPlain());
    }

    @Test
    void insecureAndNoAuthSplitAcrossGroupAndLeafAreBothVisible() {
        RootCommand root = new RootCommand();
        CommandLine commandLine = new CommandLine(root);
        commandLine.parseArgs("--insecure", "leaf", "--no-auth");
        CommandLine leaf = commandLine.getSubcommands().get("leaf");

        BaseCommand leafCommand = (BaseCommand) leaf.getCommand();
        assertTrue(leafCommand.getInsecure());
        assertTrue(leafCommand.isNoAuth());
    }

    @CommandLine.Command(name = "root", subcommands = LeafCommand.class)
    static class RootCommand extends BaseCommand {
        @Override
        public Integer doCall(Terminal terminal, WanakuPrinter printer) {
            return EXIT_OK;
        }
    }

    @CommandLine.Command(name = "leaf")
    static class LeafCommand extends BaseCommand {
        @Override
        public Integer doCall(Terminal terminal, WanakuPrinter printer) {
            return EXIT_OK;
        }
    }
}
