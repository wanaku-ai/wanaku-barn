package ai.wanaku.cli.main.commands.evaluators;

import jakarta.ws.rs.WebApplicationException;

import org.jline.terminal.Terminal;
import ai.wanaku.capabilities.sdk.api.types.WanakuResponse;
import ai.wanaku.cli.main.commands.BaseCommand;
import ai.wanaku.cli.main.support.WanakuPrinter;
import ai.wanaku.core.services.api.EvaluatorRevision;
import ai.wanaku.core.services.api.EvaluatorsService;
import picocli.CommandLine;

import static ai.wanaku.cli.main.support.ResponseHelper.commonResponseErrorHandler;

/**
 * Shows the active evaluator configuration revision.
 */
@CommandLine.Command(name = "active", description = "Show the active evaluator configuration revision")
public class EvaluatorsRevisionsActive extends BaseCommand {

    EvaluatorsService evaluatorsService;

    @Override
    public Integer doCall(Terminal terminal, WanakuPrinter printer) throws Exception {
        evaluatorsService = initAuthenticatedServiceIfNeeded(
                evaluatorsService, EvaluatorsService.class, apiHostOptions().host());

        try {
            WanakuResponse<EvaluatorRevision> response = evaluatorsService.activeRevision();
            EvaluatorRevision revision = response.data();
            if (revision == null) {
                printer.printInfoMessage("No active evaluator revision.");
                return EXIT_OK;
            }
            EvaluatorRevisionPrinter.print(printer, revision);
            return EXIT_OK;
        } catch (WebApplicationException ex) {
            commonResponseErrorHandler(ex.getResponse());
            return EXIT_ERROR;
        }
    }
}
