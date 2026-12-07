package demo.eval.domain;

/** An insurance policy. Amounts are in cents. Dates are ISO dates. */
public record Policy(
  String id,
  String holder,
  String product,
  String status,
  int monthlyPremiumCents,
  String nextPremiumDue
) {}
