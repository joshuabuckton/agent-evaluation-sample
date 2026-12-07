package demo.eval.application;

import demo.eval.domain.Claim;
import demo.eval.domain.Policy;
import java.util.Map;
import java.util.NoSuchElementException;

/** Fixed sample data. The golden cases in src/test/resources/eval refer to these records. */
public final class InMemoryPolicyService implements PolicyService {

  private final Map<String, Policy> policies = Map.of(
    "P-1001",
    new Policy("P-1001", "Alex Tan", "Term Life 20", "active", 4500, "2026-12-15"),
    "P-1002",
    new Policy("P-1002", "Sam Lee", "Critical Illness", "lapsed", 6200, "none")
  );

  private final Map<String, Claim> claims = Map.of(
    "C-2001",
    new Claim("C-2001", "P-1001", "in review", 1200000, "waiting for the medical report"),
    "C-2002",
    new Claim("C-2002", "P-1002", "declined", 800000, "the policy lapsed before the claim date")
  );

  @Override
  public Policy getPolicy(String policyId) {
    var policy = policies.get(policyId);
    if (policy == null) throw new NoSuchElementException("no policy " + policyId);
    return policy;
  }

  @Override
  public Claim getClaim(String claimId) {
    var claim = claims.get(claimId);
    if (claim == null) throw new NoSuchElementException("no claim " + claimId);
    return claim;
  }
}
