package ai.wanaku.cli.main.support;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import org.jline.terminal.Terminal;
import ai.wanaku.cli.main.commands.BaseCommand;
import picocli.CommandLine;
import picocli.CommandLine.ParseResult;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WanakuExceptionHandlerTest {

    private static final String HOST = "http://wanaku.example.com:8080";

    @AfterEach
    void resetPlainMode() {
        WanakuPrinter.setPlainMode(false);
    }

    @ParameterizedTest
    @ValueSource(strings = {"before", "after"})
    void connectErrorMessageIncludesHostGivenBeforeOrAfterSubcommand(String placement) throws Exception {
        String message = handle(placement, new ConnectException("Connection refused"));

        assertTrue(message.contains("Unable to connect to Wanaku service at " + HOST), message);
    }

    @ParameterizedTest
    @ValueSource(strings = {"before", "after"})
    void timeoutErrorMessageIncludesHostGivenBeforeOrAfterSubcommand(String placement) throws Exception {
        String message = handle(placement, new SocketTimeoutException("Read timed out"));

        assertTrue(message.contains("Request timed out connecting to " + HOST), message);
    }

    private static String handle(String placement, Exception exception) throws Exception {
        String[] args = "before".equals(placement)
                ? new String[] {"--plain", "--host", HOST, "leaf"}
                : new String[] {"--plain", "leaf", "--host", HOST};
        CommandLine commandLine = new CommandLine(new RootCommand());
        ParseResult parseResult = commandLine.parseArgs(args);

        PrintStream originalErr = System.err;
        ByteArrayOutputStream errorOutput = new ByteArrayOutputStream();
        System.setErr(new PrintStream(errorOutput, true, StandardCharsets.UTF_8));
        try {
            int exitCode = new WanakuExceptionHandler().handleExecutionException(exception, commandLine, parseResult);
            assertEquals(BaseCommand.EXIT_ERROR, exitCode);
        } finally {
            System.setErr(originalErr);
        }
        return errorOutput.toString(StandardCharsets.UTF_8);
    }

    @CommandLine.Command(name = "root", subcommands = LeafCommand.class)
    static class RootCommand extends BaseCommand {

        @CommandLine.Mixin
        private ApiHostOptions apiOptions = new ApiHostOptions();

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
