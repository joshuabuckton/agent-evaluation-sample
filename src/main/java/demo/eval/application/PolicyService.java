package demo.eval.application;

import demo.eval.domain.Claim;
import demo.eval.domain.Policy;

/**
 * The policy administration system the agent's tools call. Both methods throw {@link
 * java.util.NoSuchElementException} for an unknown id.
 */
public interface PolicyService {
  Policy getPolicy(String policyId);

  Claim getClaim(String claimId);
}
