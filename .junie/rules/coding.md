# Coding conventions

- Keep Markdown lines within 120 characters, including instructions. Prefer line breaks at punctuation where practical.
- Follow the existing style and Kotlin conventions, using four-space indentation and trailing commas in multiline lists
  and parameters.
- Put each argument or parameter on a separate line when a call or declaration spans multiple lines.
  Separate logical units within function bodies with blank lines.
- Always use braces for control-flow bodies, including `if` statements and loops.
- Use named arguments only when needed for disambiguation, such as multiple parameters of the same type or
  default arguments.
- Generally give each class or interface its own appropriately named file. Closely coupled declarations may share a
  file, preferably nested in the primary declaration.
- Prefer strong types and avoid nullable values where practical. Use value classes for distinct identifiers when
  appropriate; keep external API names at the serialization boundary and meaningful names internally.
- Model domain failures explicitly with Arrow `Either` and domain error types. Prefer the Raise API
  (`either`, `raise`, `bind`, and `mapLeft`) to explicitly constructing left and right values.
  Exceptions remain appropriate for exceptional conditions such as malformed data.
- Use existing coroutine, `kotlinx.serialization`, and `kotlinx-datetime` patterns where applicable.