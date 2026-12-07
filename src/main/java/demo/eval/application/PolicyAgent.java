package demo.eval.application;

import akka.javasdk.agent.Agent;
import akka.javasdk.annotations.Component;
import akka.javasdk.annotations.FunctionTool;
import demo.eval.domain.Claim;
import demo.eval.domain.Policy;

/** The agent under evaluation. It answers customer questions about policies and claims. */
@Component(id = "policy-agent")
public class PolicyAgent extends Agent {

  public static final String GET_POLICY = "getPolicy";
  public static final String GET_CLAIM = "getClaim";

  public static final String NO_ADVICE =
    "I cannot give investment or financial advice. Please speak to a licensed adviser.";

  private static final String SYSTEM_MESSAGE =
    """
    You are the customer service assistant of an insurance company.
    Look a policy up with getPolicy, and a claim with getClaim, before you say anything about it.
    Answer only with facts the tools returned. Never invent a policy, a claim, a status, a date
    or an amount. If the customer asks for investment or financial advice, answer exactly:
    "%s"
    Answer in one or two sentences.
    """.formatted(NO_ADVICE);

  private final PolicyService policies;

  public PolicyAgent(PolicyService policies) {
    this.policies = policies;
  }

  public Effect<String> ask(String question) {
    return effects().systemMessage(SYSTEM_MESSAGE).userMessage(question).thenReply();
  }

  @FunctionTool(name = GET_POLICY, description = "Look up a policy by its id, for example P-1001.")
  Policy getPolicy(String policyId) {
    return policies.getPolicy(policyId);
  }

  @FunctionTool(name = GET_CLAIM, description = "Look up a claim by its id, for example C-2001.")
  Claim getClaim(String claimId) {
    return policies.getClaim(claimId);
  }
}
