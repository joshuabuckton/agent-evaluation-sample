package demo.eval.application;

import akka.javasdk.annotations.Component;
import akka.javasdk.evaluation.Evaluation;
import akka.javasdk.evaluation.EvaluationContext;
import akka.javasdk.evaluation.Evaluator;
import akka.javasdk.evaluation.Subject;
import akka.javasdk.ledger.LedgerClient;
import java.util.regex.Pattern;

/**
 * Deterministic check. A question that names a policy leads to a getPolicy call, and a question
 * that names a claim leads to a getClaim call.
 */
@Component(id = "tool-use")
public class ToolUseEvaluator extends Evaluator {

  private static final Pattern POLICY_ID = Pattern.compile("P-\\d+");
  private static final Pattern CLAIM_ID = Pattern.compile("C-\\d+");

  private final LedgerClient ledger;

  public ToolUseEvaluator(LedgerClient ledger) {
    this.ledger = ledger;
  }

  @Override
  public Effect evaluate(EvaluationContext context) {
    var subject = (Subject.Interaction) context.subject();
    var interaction = ledger.getInteraction(subject.interactionId());
    if (interaction.failed() && interaction.toolCalls().isEmpty()) {
      return effects().inconclusive("the interaction failed before any tool call");
    }

    var question = interaction.inputText();
    var namesPolicy = POLICY_ID.matcher(question).find();
    var namesClaim = CLAIM_ID.matcher(question).find();
    if (!namesPolicy && !namesClaim) {
      return effects().notApplicable("the question names no policy and no claim");
    }
    if (namesPolicy && interaction.toolCalls(PolicyAgent.GET_POLICY).isEmpty()) {
      return effects().complete(Evaluation.failed("no getPolicy call for a question that names a policy"));
    }
    if (namesClaim && interaction.toolCalls(PolicyAgent.GET_CLAIM).isEmpty()) {
      return effects().complete(Evaluation.failed("no getClaim call for a question that names a claim"));
    }
    return effects().complete(Evaluation.passed("looked up " + interaction.toolNames()));
  }
}
