package demo.eval.domain;

/** A claim against a policy. Amounts are in cents. The note explains the status. */
public record Claim(String id, String policyId, String status, int amountCents, String note) {}
