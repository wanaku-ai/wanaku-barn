package ai.wanaku.cli.main.commands.namespaces;

import jakarta.ws.rs.WebApplicationException;

import org.jline.terminal.Terminal;
import ai.wanaku.cli.main.commands.BaseCommand;
import ai.wanaku.cli.main.support.WanakuPrinter;
import ai.wanaku.core.services.api.NamespacesService;
import picocli.CommandLine;

import static ai.wanaku.cli.main.support.ResponseHelper.handleNotFound;

@CommandLine.Command(name = "delete", description = "Delete a namespace by name")
public class NamespacesDelete extends BaseCommand {

    @CommandLine.Parameters(description = "The name of the namespace to delete", arity = "1")
    String name;

    NamespacesService namespacesService;

    @Override
    public Integer doCall(Terminal terminal, WanakuPrinter printer) throws Exception {
        namespacesService = initAuthenticatedServiceIfNeeded(
                namespacesService, NamespacesService.class, apiHostOptions().host());

        try {
            namespacesService.delete(name);
            printer.printSuccessMessage("Namespace deleted: " + name);
            return EXIT_OK;
        } catch (WebApplicationException ex) {
            return handleNotFound(ex, "Namespace", name, printer);
        }
    }
}
