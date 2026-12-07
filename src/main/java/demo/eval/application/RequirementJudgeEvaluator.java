package demo.eval.application;

import akka.javasdk.annotations.Component;
import akka.javasdk.client.ComponentClient;
import akka.javasdk.evaluation.Evaluation;
import akka.javasdk.evaluation.EvaluationContext;
import akka.javasdk.evaluation.Evaluator;
import akka.javasdk.evaluation.Subject;
import akka.javasdk.ledger.LedgerClient;

/**
 * LLM judge. Asks {@link PolicyJudge} to score the reply against the {@code criterion} in the
 * configuration of this evaluator, and passes when the score reaches {@code threshold}.
 */
@Component(id = "requirement-judge")
public class RequirementJudgeEvaluator extends Evaluator {

  private final ComponentClient componentClient;
  private final LedgerClient ledger;

  public RequirementJudgeEvaluator(ComponentClient componentClient, LedgerClient ledger) {
    this.componentClient = componentClient;
    this.ledger = ledger;
  }

  @Override
  public Effect evaluate(EvaluationContext context) {
    var criterion = context.config().getString("criterion");
    var threshold = context.config().getDouble("threshold");

    var subject = (Subject.Interaction) context.subject();
    var interaction = ledger.getInteraction(subject.interactionId());
    if (interaction.failed()) {
      return effects().inconclusive("the interaction failed, there is no reply to judge");
    }

    var verdict = componentClient
      .forAgent()
      .inSession(context.evaluationId())
      .method(PolicyJudge::judge)
      .invoke(new PolicyJudge.Request(criterion, interaction.transcript()));

    return effects()
      .complete(Evaluation.of(verdict.score() >= threshold, verdict.reason()).withScore(verdict.score()));
  }
}
