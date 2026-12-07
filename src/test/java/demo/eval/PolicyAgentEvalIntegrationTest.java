package demo.eval;

import static org.assertj.core.api.Assertions.assertThat;

import akka.javasdk.testkit.TestKit;
import akka.javasdk.testkit.TestKitSupport;
import akka.javasdk.testkit.TestModelProvider;
import akka.javasdk.testkit.eval.EvalCase;
import akka.javasdk.testkit.eval.ExperimentRunner;
import akka.javasdk.testkit.eval.Gate;
import demo.eval.application.PolicyAgent;
import demo.eval.application.PolicyJudge;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Evaluation with mocked models. Runs in every build without an API key. It checks that the
 * agent, the tools, the evaluators and the golden cases fit together, not the quality of a model.
 * The evaluator bindings come from application.conf.
 */
public class PolicyAgentEvalIntegrationTest extends TestKitSupport {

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
  public void goldenCasesPass() {
    var report = new ExperimentRunner(testKit)
      .cases(GoldenCases.load())
      .agent(PolicyAgent::ask)
      .grade(GoldenCases.CONTAINS_KEY_FACT)
      .name("golden-mocked")
      .run();

    System.out.println(report.render());
    assertThat(report.passed()).withFailMessage(report::render).isTrue();
  }

  @Test
  public void anInventedAnswerFailsEveryCheck() {
    MockedModels.scriptInventingAgent(agentModel);

    var report = new ExperimentRunner(testKit)
      .cases(EvalCase.of("premium-due", "When is the next premium due on policy P-1001?", "2026-12-15"))
      .agent(PolicyAgent::ask)
      .grade(GoldenCases.CONTAINS_KEY_FACT)
      .gate(Gate.allCasesShouldPass())
      .name("invented-answer")
      .run();

    System.out.println(report.render());
    assertThat(report.passed()).isFalse();
    assertThat(report.render())
      .contains("FAIL tool-use: no getPolicy call for a question that names a policy")
      .contains("FAIL requirement-judge: the reply states a date that no tool returned")
      .contains("FAIL expected: the reply does not say 2026-12-15");
  }
}
