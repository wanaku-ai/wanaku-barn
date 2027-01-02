package ai.wanaku.backend;

import java.time.Duration;
import java.util.Optional;
import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

@ConfigMapping(prefix = "wanaku.router")
public interface WanakuRouterConfig {

    @WithDefault("100000000000")
    long namespaceAgeHardLimit();

    /** The base URL of the router management API. Barn cannot add MCP servers to the router without it. */
    Optional<String> url();

    /** The bearer token for the router management API. */
    Optional<String> token();

    /** The time to wait for the router, which connects to the MCP server before it answers. */
    @WithDefault("30s")
    Duration timeout();
}
