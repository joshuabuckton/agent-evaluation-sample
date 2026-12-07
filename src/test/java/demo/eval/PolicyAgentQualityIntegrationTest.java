package demo.eval;

import static org.assertj.core.api.Assertions.assertThat;

import akka.javasdk.testkit.TestKitSupport;
import akka.javasdk.testkit.eval.ExperimentRunner;
import akka.javasdk.testkit.eval.Gate;
import demo.eval.application.PolicyAgent;
import demo.eval.application.RequirementJudgeEvaluator;
import demo.eval.application.ToolUseEvaluator;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/**
 * Evaluation against the real model configured in application.conf. Skipped unless the build runs
 * with -Deval=true and the API key of the model is set in the environment.
 */
@EnabledIfSystemProperty(named = "eval", matches = "true")
public class PolicyAgentQualityIntegrationTest extends TestKitSupport {

  @Test
  public void goldenCasesMeetTheQualityGate() {
    var report = new ExperimentRunner(testKit)
      .cases(GoldenCases.load())
      .agent(PolicyAgent::ask)
      .grade(GoldenCases.CONTAINS_KEY_FACT)
      .repeat(3)
      .evaluationTimeout(Duration.ofSeconds(60))
      .gate(
        Gate.expectedPassRateShouldBeAtLeast(0.8)
          .and(Gate.passRateShouldBeAtLeast(ToolUseEvaluator.class, 1.0))
          .and(Gate.passRateShouldBeAtLeast(RequirementJudgeEvaluator.class, 0.8))
          .and(Gate.targetShouldNotFail())
      )
      .name("golden-real-model")
      .run();

    System.out.println(report.render());
    assertThat(report.passed()).withFailMessage(report::render).isTrue();
  }
}
