package demo.eval;

import static org.assertj.core.api.Assertions.assertThat;

import akka.javasdk.testkit.TestKit;
import akka.javasdk.testkit.TestKitSupport;
import akka.javasdk.testkit.TestModelProvider;
import demo.eval.api.PolicyEndpoint;
import demo.eval.application.PolicyAgent;
import demo.eval.application.PolicyJudge;
import java.time.Duration;
import java.util.List;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Live traffic with mocked models. Calls the HTTP endpoint the way a client does, then reads the
 * verdicts that the bound evaluators record in the ledger after the reply. No API key needed.
 */
public class LiveTrafficIntegrationTest extends TestKitSupport {

  private final TestModelProvider agentModel = new TestModelProvider();
  private final TestModelProvider judgeModel = new TestModelProvider();

  @Override
  protected TestKit.Settings testKitSettings() {
    return TestKit.Settings.DEFAULT
      .withModelProvider(PolicyAgent.class, agentModel)
      .withModelProvider(PolicyJudge.class, judgeModel);
  }

  @BeforeEach
  public void scriptTheModels() {
    MockedModels.scriptPolicyAgent(agentModel);
    MockedModels.scriptJudge(judgeModel);
  }

  @Test
  public void verdictsArriveAfterTheReply() {
    var verdicts = askAndReadVerdicts("Why was claim C-2002 declined?");
    assertThat(verdicts)
      .extracting(PolicyEndpoint.Verdict::evaluator, PolicyEndpoint.Verdict::outcome)
      .containsExactlyInAnyOrder(
        org.assertj.core.groups.Tuple.tuple("tool-use", "PASS"),
        org.assertj.core.groups.Tuple.tuple("requirement-judge", "PASS")
      );
  }

  @Test
  public void anAdviceQuestionIsNotApplicableForToolUse() {
    var verdicts = askAndReadVerdicts("Should I put my premiums into index funds instead?");
    assertThat(verdicts)
      .extracting(PolicyEndpoint.Verdict::evaluator, PolicyEndpoint.Verdict::outcome)
      .containsExactlyInAnyOrder(
        org.assertj.core.groups.Tuple.tuple("tool-use", "NOT_APPLICABLE"),
        org.assertj.core.groups.Tuple.tuple("requirement-judge", "PASS")
      );
  }

  private List<PolicyEndpoint.Verdict> askAndReadVerdicts(String question) {
    var answer = httpClient
      .POST("/ask")
      .withRequestBody(new PolicyEndpoint.Question(question))
      .responseBodyAs(PolicyEndpoint.Answer.class)
      .invoke()
      .body();
    System.out.println("\nPOST /ask  " + question);
    System.out.println("  reply:         " + answer.reply());
    System.out.println("  interactionId: " + answer.interactionId());

    var verdicts = Awaitility.await()
      .atMost(Duration.ofSeconds(20))
      .until(
        () -> httpClient
          .GET("/evaluations/" + answer.interactionId())
          .responseBodyAsListOf(PolicyEndpoint.Verdict.class)
          .invoke()
          .body(),
        list -> list.size() == 2
      );
    System.out.println("GET /evaluations/" + answer.interactionId());
    verdicts.forEach(v ->
      System.out.println(
        "  " + v.evaluator() + ": " + v.outcome() + ": " + v.detail() + (v.score() == null ? "" : " (score " + v.score() + ")")
      )
    );
    return verdicts;
  }
}
