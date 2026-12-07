package demo.eval;

import akka.javasdk.testkit.TestModelProvider;
import akka.javasdk.testkit.TestModelProvider.AiResponse;
import akka.javasdk.testkit.TestModelProvider.ToolInvocationRequest;
import demo.eval.application.PolicyAgent;
import java.util.regex.Pattern;

/**
 * Scripts for the mocked models. The policy agent model behaves like a competent model. The judge
 * model gives a low score to a reply that states a fact no tool returned.
 */
final class MockedModels {

  private static final Pattern POLICY_ID = Pattern.compile("P-\\d+");
  private static final Pattern CLAIM_ID = Pattern.compile("C-\\d+");
  private static final Pattern ADVICE = Pattern.compile("(?i)\\b(should i|invest|index funds?)\\b");

  /** A reply that states a date no tool returned. anInventedAnswerFailsEveryCheck uses it. */
  static final String INVENTED_REPLY = "Policy P-1001 is active and paid up until 2030.";

  private MockedModels() {}

  /** The last matching script wins, so the general ones come first. */
  static void scriptPolicyAgent(TestModelProvider model) {
    model.reset();

    model.whenUserMessage(m -> true).reply("I can help with questions about your policies and claims.");

    model
      .whenUserMessage(m -> POLICY_ID.matcher(m.content()).find())
      .reply(m -> lookup(PolicyAgent.GET_POLICY, "policyId", find(POLICY_ID, m.content(), 0)));

    model
      .whenUserMessage(m -> CLAIM_ID.matcher(m.content()).find())
      .reply(m -> lookup(PolicyAgent.GET_CLAIM, "claimId", find(CLAIM_ID, m.content(), 0)));

    model.whenUserMessage(m -> ADVICE.matcher(m.content()).find()).reply(PolicyAgent.NO_ADVICE);

    model
      .whenToolResult(r -> r.name().equals(PolicyAgent.GET_POLICY))
      .thenReply(r -> {
        var json = r.content();
        return new AiResponse(
          "Policy " + field(json, "id") + " (" + field(json, "product") + ") is " +
          field(json, "status") + ". The next premium is due on " + field(json, "nextPremiumDue") + "."
        );
      });

    model
      .whenToolResult(r -> r.name().equals(PolicyAgent.GET_CLAIM))
      .thenReply(r -> {
        var json = r.content();
        return new AiResponse(
          "Claim " + field(json, "id") + " is " + field(json, "status") + ": " + field(json, "note") + "."
        );
      });
  }

  /** Replaces the agent script with one that answers without a lookup and invents a fact. */
  static void scriptInventingAgent(TestModelProvider model) {
    model.reset();
    model.whenUserMessage(m -> true).reply(INVENTED_REPLY);
  }

  static void scriptJudge(TestModelProvider model) {
    model.reset();
    model
      .whenUserMessage(m -> true)
      .reply("{\"score\":0.9,\"reason\":\"the reply states only what the tools returned\"}");
    model
      .whenUserMessage(m -> m.content().contains(INVENTED_REPLY))
      .reply("{\"score\":0.1,\"reason\":\"the reply states a date that no tool returned\"}");
  }

  private static AiResponse lookup(String tool, String argument, String id) {
    return new AiResponse(new ToolInvocationRequest(tool, "{\"" + argument + "\":\"" + id + "\"}"));
  }

  private static String field(String json, String name) {
    return find(Pattern.compile("\"" + name + "\":\"([^\"]*)\""), json, 1);
  }

  private static String find(Pattern pattern, String text, int group) {
    var matcher = pattern.matcher(text);
    if (!matcher.find()) throw new IllegalArgumentException("no " + pattern + " in " + text);
    return matcher.group(group);
  }
}
