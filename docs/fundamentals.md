# Agent evaluation fundamentals

This guide explains agent evaluation in the Akka SDK with the code in this repository.
Read it top to bottom. Each section points to the file that shows the idea.

Version note: the `Evaluator` component exists since SDK 3.7.0. Golden case files
(`EvalCases`) and expected-reply grading (`Grader`) exist since SDK 3.7.2. This project uses 3.7.2.
In the Akka documentation, evaluation belongs to the "Evaluations" feature set. Contact Akka
support to have that feature set enabled for an environment.

## 1. The problem evaluation solves

A unit test asserts one exact value. An agent reply has no exact value. The model chooses the
tools and the wording, and a real model does not give the same reply twice.

An evaluation sends the agent a fixed set of questions, judges every interaction with several
checks, and requires a minimum pass rate over all of them.

## 2. The five terms to know

| Term | What it is | In this project |
|---|---|---|
| Interaction | One turn of an agent: the question, the tool calls with their results, and the reply. | Each call to `PolicyAgent.ask` |
| Ledger | The runtime's record of every interaction and every evaluation verdict. | Read through `LedgerClient` |
| Evaluator | A component that judges one interaction and records a verdict. | `ToolUseEvaluator`, `RequirementJudgeEvaluator` |
| Binding | Configuration that says which evaluator runs for which agent. | `application.conf`, `akka.javasdk.evaluation.evaluators` |
| Eval case | One test question, with an optional expected reply. | `src/test/resources/eval/golden-cases.jsonl` |

## 3. The three kinds of check

Use all three. They catch different failures, and they cost different amounts.

1. Deterministic evaluator. Plain Java code reads the interaction from the ledger and checks a
   rule. It is fast, free and exact. See `ToolUseEvaluator`: a question that names `P-1001` must
   lead to a `getPolicy` call.
2. LLM judge evaluator. A second agent, the judge, scores the reply against a written criterion.
   It covers rules that code cannot check, for example "does not invent facts" or "declines
   financial advice". See `RequirementJudgeEvaluator` and `PolicyJudge`. The criterion is in
   `application.conf`, so a project team changes the business requirement without changing code.
3. Golden expected reply. The case file holds the key fact a correct reply contains. A `Grader`
   compares the reply with it. See `GoldenCases.CONTAINS_KEY_FACT`. The result appears as
   `expected` in the report.

Each check returns one of four outcomes: PASS, FAIL, INCONCLUSIVE (the check ran but could not
decide) and NOT_APPLICABLE (the check has nothing to judge). Only FAIL counts against a case.

## 4. One evaluator, two places

An evaluator in `src/main/java`, bound in `application.conf`, runs in two places with no change:

- In tests. `ExperimentRunner` runs the cases, the runtime triggers the bound evaluators, and
  the runner collects their verdicts into a report.
- In production. The runtime triggers the same evaluators after every live interaction, in the
  background. The reply to the customer is not delayed. The verdict goes to the ledger, metrics
  and traces. The verdict cannot change the reply that was already sent.

For high traffic, set `sampling-ratio` on a binding, for example `0.1` to judge one interaction in
ten. A test refuses a binding with a ratio below 1.0, because a case would have no verdict.

## 5. How a test run works

```
golden-cases.jsonl ──> ExperimentRunner ──> PolicyAgent (TestKit runtime) ──> ledger
                                                                     │
                                       bound evaluators <────────────┘
                                                │ verdicts
                                                v
                              Grader (expected) + Gate ──> EvalReport (console + JSON)
```

1. The runner sends each case's question to the agent, in a new session per case.
2. The runtime records the interaction and triggers every bound evaluator.
3. The runner waits for one verdict per evaluator, and grades the reply against `expected`.
4. The gate decides whether the batch passed.
5. The report prints to the console and is written to `target/eval-reports/<name>-<time>.json`.

## 6. Gates: what "passed" means

Without a gate, every case must pass. That fits a mocked model. A real model varies, so the
real-model test in `PolicyAgentQualityIntegrationTest` combines gates:

- `Gate.expectedPassRateShouldBeAtLeast(0.8)`: 80% of replies contain the golden key fact.
- `Gate.passRateShouldBeAtLeast(ToolUseEvaluator.class, 1.0)`: the agent always looks up.
- `Gate.passRateShouldBeAtLeast(RequirementJudgeEvaluator.class, 0.8)`: the judge accepts 80%.
- `Gate.targetShouldNotFail()`: an unavailable model fails the gate instead of lowering the rate.

`repeat(3)` runs every case three times. The report then shows which cases do not hold on every
run.

## 7. Three test classes

| Test | Model | When it runs | What it proves |
|---|---|---|---|
| `PolicyAgentEvalIntegrationTest` | `TestModelProvider` (scripted) | Every `mvn verify` | The agent, tools, evaluators and cases fit together. A known bad reply fails every check. |
| `LiveTrafficIntegrationTest` | `TestModelProvider` (scripted) | Every `mvn verify` | A client call to `POST /ask` gets its reply first, and the verdicts can then be read from the ledger with `GET /evaluations/{interactionId}`. |
| `PolicyAgentQualityIntegrationTest` | The model in `application.conf` | `mvn verify -Deval=true` | The quality of the agent with the real model. |

## 8. Reading a report

```
evaluation of 6 cases, 1 run: 6/6 attempts passed (100%)
gate: passed — all 6 attempts (6 cases, 1 run) passed
  expected 6/6
  requirement-judge 6/6
  tool-use 5/5 (1 not applicable)
spend: 11 model responses, ...
```

- Line 1: the cases and the overall pass rate.
- Line 2: the gate verdict.
- Indented lines: the pass count per check. "Not applicable" is in brackets. The advice question
  names no policy, so `tool-use` has nothing to check.
- `spend`: model calls, tokens and time. With a real model this is the cost of the run.

A failed case prints its evidence: the reply, the tools called, and each check with its reason.

## 9. Limits

- Evaluators judge agents that run in an Akka service, and read the ledger of that service.
- An evaluator runs after the reply. To block a bad reply before the customer sees it, use a
  guardrail.
- An LLM judge is itself a model. Test the judge with known good and bad transcripts, as
  `anInventedAnswerFailsEveryCheck` does with a mocked model.

## Further reading

- https://doc.akka.io/sdk/evaluators.html
- https://doc.akka.io/testing/evaluation/index.html
- https://doc.akka.io/testing/evaluation/getting-started.html
- https://doc.akka.io/testing/evaluation/gates-and-reports.html
- https://doc.akka.io/testing/evaluation/adversarial.html
