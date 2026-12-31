package ai.wanaku.cli.main.support;

import picocli.CommandLine;
import picocli.CommandLine.Option;

/**
 * Shared Picocli options for the commands that call the Barn API.
 * <p>
 * The options are declared on the Barn command groups ({@code service}, {@code data-store},
 * {@code backup}) and inherited by their subcommands, so they can be given at any level below the group.
 * </p>
 * <p>
 * By default, the commands reach Barn through the Wanaku plugin proxy at {@code --host}.
 * With {@code --direct-access}, they call Barn at {@code --host} without the plugin path.
 * </p>
 */
public class BarnApiOptions extends ApiHostOptions {

    /** The path where Wanaku proxies the Barn API. */
    public static final String PLUGIN_PATH = "/api/plugins/wanaku-barn/wanaku-barn-api";

    @Option(
            names = {"--direct-access"},
            description = "Call Barn directly at --host, without the Wanaku plugin proxy",
            scope = CommandLine.ScopeType.INHERIT)
    boolean directAccess;

    /**
     * Returns the base URI of the Barn API.
     *
     * @return the Wanaku plugin proxy URI, or the host itself with direct access
     */
    public String baseUri() {
        String base = host();
        base = base.endsWith("/") ? base.substring(0, base.length() - 1) : base;
        return directAccess ? base : base + PLUGIN_PATH;
    }

    /**
     * Finds the Barn options declared on the nearest ancestor command.
     *
     * @param spec the command specification of the running leaf command
     * @return the options of the nearest ancestor that declares them, or a default instance
     */
    public static BarnApiOptions resolve(CommandLine.Model.CommandSpec spec) {
        ApiHostOptions options = ApiHostOptions.resolve(spec);
        if (options instanceof BarnApiOptions barn) {
            return barn;
        }
        BarnApiOptions result = new BarnApiOptions();
        result.host = options.host();
        return result;
    }
}
