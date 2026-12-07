# Agent evaluation sample: evaluators and golden test cases

This sample shows how to evaluate an AI agent with Akka SDK evaluators. An insurance customer
service agent answers questions about policies and claims. Two evaluators judge every interaction
of the agent, in tests and on live traffic. Golden test cases with an expected key fact are kept
in a JSON Lines file, and the TestKit runner gates the build on them.

The sample uses the Akka SDK only. Read [docs/fundamentals.md](docs/fundamentals.md) for the
concepts, with a pointer to the code for each one.

## What the sample shows

| Question | Answer in the sample | Where to look |
|---|---|---|
| How do you check what the agent did, not only what it said? | A plain Java evaluator reads the interaction from the ledger and checks the tool calls. | `ToolUseEvaluator` |
| How do you check a rule that code cannot check? | An evaluator calls a judge agent with a criterion from configuration and passes at a threshold. | `RequirementJudgeEvaluator`, `PolicyJudge` |
| How is an evaluator attached to an agent? | A binding in configuration, keyed by the evaluator's component id. | `application.conf` |
| How do you test an agent before release? | Golden cases in a file, run by `ExperimentRunner` with a grader and a gate. | `golden-cases.jsonl`, `PolicyAgentEvalIntegrationTest` |
| What does a failure look like? | A scripted bad reply fails all three checks, each with its reason. | `PolicyAgentEvalIntegrationTest.anInventedAnswerFailsEveryCheck` |
| How do you read verdicts at run time? | `LedgerClient.getEvaluations(interactionId)`, after the reply. | `PolicyEndpoint`, `LiveTrafficIntegrationTest` |

## Layout

```
src/main/java/demo/eval/
  application/PolicyAgent.java                 the agent under evaluation, with two tools
  application/ToolUseEvaluator.java            deterministic evaluator
  application/RequirementJudgeEvaluator.java   judge evaluator, criterion in application.conf
  application/PolicyJudge.java                 the judge agent
  application/InMemoryPolicyService.java       sample data: P-1001, P-1002, C-2001, C-2002
  api/PolicyEndpoint.java                      POST /ask, GET /evaluations/{interactionId}
src/main/resources/application.conf            model and evaluator bindings
src/test/resources/eval/golden-cases.jsonl     golden cases
src/test/java/demo/eval/
  PolicyAgentEvalIntegrationTest.java          golden cases with mocked models
  LiveTrafficIntegrationTest.java              POST /ask, then the verdicts, mocked models
  PolicyAgentQualityIntegrationTest.java       golden cases with a real model, -Deval=true only
```

## Build and test

You need Java 21 or later and the Akka repository token in your Maven settings. The tests use
mocked models, so no model API key is needed.

```bash
mvn verify
```

The console shows two reports:

- `golden-mocked`: six cases pass. `tool-use` is not applicable to the advice question, because
  the question names no policy or claim.
- `invented-answer`: the model is scripted to answer without a lookup and to invent a date. The
  expected value, the judge and `tool-use` all fail, each with its reason.

Each report is also written as JSON to `target/eval-reports/`.

To add a golden case, add a line to `golden-cases.jsonl` and run `mvn verify` again. A case whose
reply misses the expected fact fails the build.

To run one test class:

```bash
mvn verify -Dit.test=LiveTrafficIntegrationTest
```

## With a real model

These need a model API key. The default model is set in `application.conf`.

`PolicyAgentQualityIntegrationTest` runs every case three times behind a pass-rate gate:

```bash
export OPENAI_API_KEY=...
```

```bash
mvn verify -Deval=true
```

To run the service locally and call it:

```bash
mvn compile exec:java
```

```bash
curl -s localhost:9000/ask -H 'Content-Type: application/json' -d '{"question":"Why was claim C-2002 declined?"}'
```

The reply carries an `interactionId`. The evaluators run after the reply, so read the verdicts a
few seconds later:

```bash
curl -s localhost:9000/evaluations/<interactionId>
```

To use Anthropic instead, set `model-provider = anthropic` in `application.conf` and export
`ANTHROPIC_API_KEY`.

## Documentation

- [Evaluators](https://doc.akka.io/sdk/evaluators.html)
- [Evaluator examples](https://doc.akka.io/sdk/evaluators/examples.html)
- [Testing: evaluation](https://doc.akka.io/testing/evaluation/index.html)
- [Testing: getting started](https://doc.akka.io/testing/evaluation/getting-started.html)
- [Testing: gates and reports](https://doc.akka.io/testing/evaluation/gates-and-reports.html)
