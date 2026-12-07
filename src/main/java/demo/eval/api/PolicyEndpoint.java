package demo.eval.api;

import akka.javasdk.annotations.Acl;
import akka.javasdk.annotations.http.Get;
import akka.javasdk.annotations.http.HttpEndpoint;
import akka.javasdk.annotations.http.Post;
import akka.javasdk.client.ComponentClient;
import akka.javasdk.ledger.EvaluationRecord;
import akka.javasdk.ledger.LedgerClient;
import demo.eval.application.PolicyAgent;
import java.util.List;
import java.util.UUID;

/**
 * Sample endpoint. POST /ask sends a question to the agent and returns the reply with the id of the
 * interaction. GET /evaluations/{interactionId} returns the verdicts the bound evaluators recorded
 * for that interaction. The evaluators run in the background, so the verdicts appear a few
 * seconds after the reply.
 */
// Open to the internet to make the sample easy to call. Restrict this for a real service.
@Acl(allow = @Acl.Matcher(principal = Acl.Principal.INTERNET))
@HttpEndpoint
public class PolicyEndpoint {

  public record Question(String question) {}

  public record Answer(String reply, String interactionId) {}

  public record Verdict(String evaluator, String outcome, String detail, Double score) {}

  private final ComponentClient componentClient;
  private final LedgerClient ledger;

  public PolicyEndpoint(ComponentClient componentClient, LedgerClient ledger) {
    this.componentClient = componentClient;
    this.ledger = ledger;
  }

  @Post("/ask")
  public Answer ask(Question request) {
    var reply = componentClient
      .forAgent()
      .inSession(UUID.randomUUID().toString())
      .method(PolicyAgent::ask)
      .withDetailedReply()
      .invoke(request.question());
    return new Answer(reply.value(), reply.interactionId().orElse(""));
  }

  @Get("/evaluations/{interactionId}")
  public List<Verdict> evaluations(String interactionId) {
    return ledger.getEvaluations(interactionId).stream().map(PolicyEndpoint::toVerdict).toList();
  }

  private static Verdict toVerdict(EvaluationRecord record) {
    var evaluator = record.evaluatorComponentId();
    return switch (record.outcome()) {
      case EvaluationRecord.Outcome.Verdict v -> new Verdict(
        evaluator,
        v.evaluation().passed() ? "PASS" : "FAIL",
        v.evaluation().explanation(),
        v.evaluation().score().orElse(null)
      );
      case EvaluationRecord.Outcome.Inconclusive i -> new Verdict(evaluator, "INCONCLUSIVE", i.reason(), null);
      case EvaluationRecord.Outcome.NotApplicable n -> new Verdict(evaluator, "NOT_APPLICABLE", n.reason(), null);
      case EvaluationRecord.Outcome.Failed f -> new Verdict(evaluator, "ERROR", f.reason(), null);
    };
  }
}
