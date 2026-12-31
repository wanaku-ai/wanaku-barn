package ai.wanaku.cli.main.support;

import picocli.CommandLine;
import picocli.CommandLine.Option;

/**
 * Shared Picocli option for the Wanaku management API host.
 * <p>
 * The option is declared on the API command groups and inherited by their subcommands, so it can be
 * given at any level below the group. The nearest ancestor group provides the resolved value.
 * </p>
 */
public class ApiHostOptions {

    /**
     * Implemented by command groups that expose {@link ApiHostOptions} to their subcommands.
     */
    public interface Provider {
        ApiHostOptions apiOptions();
    }

    public static final String DEFAULT_HOST = "http://localhost:8080";

    @Option(
            names = {"--host"},
            description = "The Wanaku API host (default: ${DEFAULT-VALUE})",
            defaultValue = DEFAULT_HOST,
            arity = "0..1",
            scope = CommandLine.ScopeType.INHERIT)
    String host;

    /**
     * Returns the configured host, or the default host when the option was not set.
     *
     * @return the Wanaku API host
     */
    public String host() {
        return host != null ? host : DEFAULT_HOST;
    }

    /**
     * Finds the API host options declared on the nearest ancestor command.
     *
     * @param spec the command specification of the running leaf command
     * @return the options of the nearest ancestor that declares them, or a default instance
     */
    public static ApiHostOptions resolve(CommandLine.Model.CommandSpec spec) {
        for (CommandLine.Model.CommandSpec current = spec; current != null; current = current.parent()) {
            if (current.userObject() instanceof Provider provider) {
                return provider.apiOptions();
            }
        }
        return new ApiHostOptions();
    }
}
