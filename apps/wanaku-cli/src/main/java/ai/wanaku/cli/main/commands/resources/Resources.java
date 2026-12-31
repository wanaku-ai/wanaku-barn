package ai.wanaku.cli.main.commands.resources;

import org.jline.terminal.Terminal;
import ai.wanaku.cli.main.commands.BaseCommand;
import ai.wanaku.cli.main.support.ApiHostOptions;
import ai.wanaku.cli.main.support.WanakuPrinter;
import picocli.CommandLine;

@CommandLine.Command(
        name = "resources",
        description = "Manage resources",
        subcommands = {ResourcesList.class, ResourcesShow.class})
public class Resources extends BaseCommand implements ApiHostOptions.Provider {

    @CommandLine.Mixin
    private ApiHostOptions apiOptions = new ApiHostOptions();

    @Override
    public ApiHostOptions apiOptions() {
        return apiOptions;
    }

    @Override
    public Integer doCall(Terminal terminal, WanakuPrinter printer) {
        CommandLine.usage(this, System.out);
        return EXIT_ERROR;
    }
}
