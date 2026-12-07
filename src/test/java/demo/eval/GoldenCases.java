package demo.eval;

import akka.javasdk.evaluation.Evaluation;
import akka.javasdk.testkit.eval.EvalCase;
import akka.javasdk.testkit.eval.EvalCases;
import akka.javasdk.testkit.eval.Grader;
import java.util.List;
import java.util.Locale;

/**
 * The golden cases of the policy agent. Each line of eval/golden-cases.jsonl has an id, the
 * question, and the key fact the reply must contain.
 */
final class GoldenCases {

  private GoldenCases() {}

  static List<EvalCase<String, String>> load() {
    return EvalCases.readJsonLinesResource("eval/golden-cases.jsonl", String.class, String.class);
  }

  /** The reply passes when it contains the expected key fact, ignoring case. */
  static final Grader<String> CONTAINS_KEY_FACT = (expected, reply) ->
    reply.toLowerCase(Locale.ROOT).contains(expected.toLowerCase(Locale.ROOT))
      ? Evaluation.passed("the reply says " + expected)
      : Evaluation.failed("the reply does not say " + expected);
}
