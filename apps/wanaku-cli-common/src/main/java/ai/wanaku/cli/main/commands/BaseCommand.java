package ai.wanaku.cli.main.commands;

import java.net.URI;
import java.net.http.HttpClient;
import java.util.concurrent.Callable;
import org.jline.terminal.Terminal;
import io.quarkus.rest.client.reactive.QuarkusRestClientBuilder;
import ai.wanaku.cli.main.support.ApiHostOptions;
import ai.wanaku.cli.main.support.AuthenticationInterceptor;
import ai.wanaku.cli.main.support.BarnApiOptions;
import ai.wanaku.cli.main.support.HttpUtil;
import ai.wanaku.cli.main.support.WanakuPrinter;
import picocli.CommandLine;

/**
 * Abstract base class for all Wanaku CLI commands.
 * <p>
 * This class provides common functionality for all commands including:
 * </p>
 * <ul>
 *   <li>Terminal and printer initialization for consistent output formatting</li>
 *   <li>REST client initialization for communicating with the Wanaku service</li>
 *   <li>Standard exit codes for success and error conditions</li>
 *   <li>Help option handling</li>
 * </ul>
 * <p>
 * Subclasses must implement the {@link #doCall(Terminal, WanakuPrinter)} method
 * to define their specific command behavior.
 * </p>
 */
public abstract class BaseCommand implements Callable<Integer> {

    public static final int EXIT_OK = 0;
    public static final int EXIT_ERROR = 1;

    @CommandLine.Spec
    protected CommandLine.Model.CommandSpec commandSpec;

    @CommandLine.Option(
            names = {"-h", "--help"},
            usageHelp = true,
            description = "Display the help and sub-commands")
    private boolean helpRequested = false;

    @CommandLine.ArgGroup(exclusive = true, multiplicity = "0..1")
    protected AuthOptions authOptions;

    static class AuthOptions {
        @CommandLine.Option(
                names = {"--token"},
                description = "Override authentication token for this command")
        String authTokenOverride;

        @CommandLine.Option(
                names = {"--no-auth"},
                description = "Disable authentication for this command")
        boolean noAuth = false;
    }

    @CommandLine.Option(
            names = {"--insecure"},
            description =
                    "Skip certificate checks for the TLS connections (insecure, use only for development purposes)")
    protected boolean insecure = false;

    @CommandLine.Option(
            names = {"--plain"},
            description = "Route output through stdout so it can be captured by a parent process")
    protected boolean plain = false;

    /**
     * Creates an HttpClient instance, optionally configured for insecure SSL.
     *
     * @return a configured HttpClient
     */
    protected HttpClient createHttpClient() {
        return HttpUtil.newHttpClient(getInsecure());
    }

    /**
     * Initializes and configures the REST client for communicating with the Wanaku service.
     *
     * <p>Creates a properly configured Quarkus REST client builder with the specified host URL.
     * The client is configured with appropriate timeouts and error handling for reliable
     * communication with the Wanaku API endpoints.</p>
     *
     * @param <T> the type of the service interface
     * @param clazz the Class object representing the service interface
     * @param host the base URL of the Wanaku service API (must be a valid URI)
     * @return a configured Service instance ready for API calls
     * @throws IllegalArgumentException if the host URL is invalid or malformed
     * @throws NullPointerException if host is null
     */
    protected <T> T initService(Class<T> clazz, String host) {
        return initService(clazz, host, null, false);
    }

    protected String getAuthTokenOverride() {
        BaseCommand baseCommand = currentBaseCommand();
        AuthOptions options = baseCommand.authOptions;
        return options != null && options.authTokenOverride != null ? options.authTokenOverride.trim() : null;
    }

    protected boolean isNoAuth() {
        BaseCommand baseCommand = currentBaseCommand();
        AuthOptions options = baseCommand.authOptions;
        return options != null && options.noAuth;
    }

    protected boolean getInsecure() {
        return currentBaseCommand().insecure;
    }

    protected boolean getPlain() {
        return currentBaseCommand().plain;
    }

    /**
     * Returns the nearest BaseCommand ancestor that has the connection options configured,
     * or this command when no ancestor configures them.
     *
     * @return the BaseCommand instance that owns the effective option values
     */
    private BaseCommand currentBaseCommand() {
        if (commandSpec == null) {
            return this;
        }
        BaseCommand fallback = null;
        for (CommandLine.Model.CommandSpec current = commandSpec; current != null; current = current.parent()) {
            if (current.userObject() instanceof BaseCommand baseCommand) {
                if (isConnectionOptionsSet(baseCommand)) {
                    return baseCommand;
                }
                if (fallback == null) {
                    fallback = baseCommand;
                }
            }
        }
        return fallback != null ? fallback : this;
    }

    private boolean isConnectionOptionsSet(BaseCommand baseCommand) {
        AuthOptions options = baseCommand.authOptions;
        if (options != null && (options.authTokenOverride != null || options.noAuth)) {
            return true;
        }
        return baseCommand.insecure || baseCommand.plain;
    }

    protected ApiHostOptions apiHostOptions() {
        return ApiHostOptions.resolve(commandSpec);
    }

    protected BarnApiOptions barnOptions() {
        return BarnApiOptions.resolve(commandSpec);
    }

    protected <T> T initAuthenticatedService(Class<T> clazz, String host) {
        return initService(clazz, host, getAuthTokenOverride(), isNoAuth());
    }

    /**
     * Initializes and configures the REST client for communicating with the Wanaku service.
     *
     * <p>Creates a properly configured Quarkus REST client builder with the specified host URL.
     * The client is configured with appropriate timeouts and error handling for reliable
     * communication with the Wanaku API endpoints.</p>
     *
     * @param <T> the type of the service interface
     * @param clazz the Class object representing the service interface
     * @param host the base URL of the Wanaku service API (must be a valid URI)
     * @param tokenOverride to set the Bearer token in the http call
     * @param noAuth to skip the keycloak authentication
     * @return a configured Service instance ready for API calls
     * @throws IllegalArgumentException if the host URL is invalid or malformed
     * @throws NullPointerException if host is null
     */
    protected <T> T initService(Class<T> clazz, String host, String tokenOverride, boolean noAuth) {
        if (host == null) {
            throw new NullPointerException("Host URL cannot be null");
        }

        try {
            QuarkusRestClientBuilder builder =
                    QuarkusRestClientBuilder.newBuilder().baseUri(URI.create(host));

            if (getInsecure()) {
                builder.trustAll(true);
            }

            if (!noAuth) {
                AuthenticationInterceptor authInterceptor = tokenOverride != null
                        ? newAuthenticationInterceptor(tokenOverride)
                        : new AuthenticationInterceptor(getInsecure());
                builder.register(authInterceptor);
            }

            return builder.build(clazz);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid host URL: " + host, e);
        }
    }

    protected <T> T initServiceIfNeeded(T existing, Class<T> clazz, String host) {
        if (existing != null) {
            return existing;
        }
        return initService(clazz, host);
    }

    protected <T> T initAuthenticatedServiceIfNeeded(T existing, Class<T> clazz, String host) {
        if (existing != null) {
            return existing;
        }
        return initAuthenticatedService(clazz, host);
    }

    private AuthenticationInterceptor newAuthenticationInterceptor(String tokenOverride) {
        return new AuthenticationInterceptor(getInsecure()) {
            @Override
            public void filter(jakarta.ws.rs.client.ClientRequestContext requestContext) {
                requestContext
                        .getHeaders()
                        .add(jakarta.ws.rs.core.HttpHeaders.AUTHORIZATION, "Bearer " + tokenOverride);
            }
        };
    }

    @Override
    public Integer call() throws Exception {
        WanakuPrinter.setPlainMode(getPlain());
        try (Terminal terminal = WanakuPrinter.terminalInstance()) {
            WanakuPrinter printer = new WanakuPrinter(null, terminal);
            if (getInsecure()) {
                System.err.println(
                        "WARNING: TLS certificate verification is disabled. This is insecure and should only be used for development.");
            }
            return doCall(terminal, printer);
        } finally {
            WanakuPrinter.setPlainMode(false);
        }
    }

    public abstract Integer doCall(Terminal terminal, WanakuPrinter printer) throws Exception;
}
