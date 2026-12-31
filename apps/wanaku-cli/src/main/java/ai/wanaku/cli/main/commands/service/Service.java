package ai.wanaku.cli.main.commands.service;

import org.jline.terminal.Terminal;
import ai.wanaku.cli.main.commands.BaseCommand;
import ai.wanaku.cli.main.support.ApiHostOptions;
import ai.wanaku.cli.main.support.BarnApiOptions;
import ai.wanaku.cli.main.support.WanakuPrinter;
import picocli.CommandLine;

@CommandLine.Command(
        name = "service",
        description = "Manage service catalogs",
        subcommands = {
            ServiceInit.class,
            ServiceExpose.class,
            ServicePackage.class,
            ServiceDeploy.class,
            ServiceValidate.class,
            ServiceTemplate.class,
            ServiceCatalog.class,
            ServiceInstructions.class,
            ServiceVersions.class,
            ServiceRemoved.class,
            ServiceRestore.class
        })
public class Service extends BaseCommand implements ApiHostOptions.Provider {

    @CommandLine.Mixin
    private BarnApiOptions apiOptions = new BarnApiOptions();

    @Override
    public BarnApiOptions apiOptions() {
        return apiOptions;
    }

    @Override
    public Integer doCall(Terminal terminal, WanakuPrinter printer) {
        CommandLine.usage(this, System.out);
        return EXIT_OK;
    }
}
