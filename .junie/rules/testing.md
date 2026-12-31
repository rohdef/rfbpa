# Testing conventions

- Use Kotest `FunSpec`, descriptive test names, and Arrow Kotest assertions such as `shouldBeRight` and `shouldBeLeft`
  for Arrow values. Compare complete expected models or collections rather than many individual fields when that
  expresses the behavior clearly.
- Put multiplatform tests in `src/commonTest`, JVM-specific multiplatform tests in `src/jvmTest`,
  and JVM server tests in `src/test`.
- Prefer real implementations and simple fakes over mocking frameworks. Do not use reflection in tests unless explicitly
  requested; if it appears necessary, warn the user and ask for instructions.
- Test observable behavior through public operations rather than testing internal helpers already exercised by those
  operations. Split tests by lookup or behavior; test save operations separately for relevant error cases when lookup
  tests already demonstrate successful saves.
- Avoid standalone tests of ordinary JSON serialization; exercise it through the system or simulated server responses.
  Direct serialization tests are appropriate for special behavior such as custom serializers. Construct response JSON as
  raw text or a JSON AST, not with the models under test.
- Do not assert on outgoing request details by default. If request behavior needs verification, prefer an appropriately
  complete service simulation. For simple Mithf response tests, follow `PlanTest` and use `MithfTestHttpServer` and
  `use` for resource cleanup.
- Fully anonymize fixture data, including IDs, names, email addresses, and tokens; use generic values.
- Run focused tests first, for example `./gradlew :mithfclient:jvmTest --tests 'dk.rohdef.mithfclient.PlanTest'` or
  `./gradlew :rest-api:test --tests 'fully.qualified.TestClass'`. Use `allTests` for multiplatform coverage when
  appropriate; report failures and blockers without weakening assertions.