package ai.wanaku.cli.main.commands.prompts;

import org.jline.terminal.Terminal;
import ai.wanaku.cli.main.commands.BaseCommand;
import ai.wanaku.cli.main.support.ApiHostOptions;
import ai.wanaku.cli.main.support.WanakuPrinter;
import picocli.CommandLine;

@CommandLine.Command(
        name = "prompts",
        description = "Manage prompts",
        subcommands = {PromptsList.class})
public class Prompts extends BaseCommand implements ApiHostOptions.Provider {

    @CommandLine.Mixin
    private ApiHostOptions apiOptions = new ApiHostOptions();

    @Override
    public ApiHostOptions apiOptions() {
        return apiOptions;
    }

    @Override
    public Integer doCall(Terminal terminal, WanakuPrinter printer) {
        CommandLine.usage(this, System.out);
        return EXIT_OK;
    }
}
