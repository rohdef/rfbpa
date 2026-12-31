# Project structure and builds

RF BPA supports helper planning and salary-system integration. The Gradle settings include:

- `helperplanning`: Kotlin Multiplatform planning domain and services.
- `rfweeks`: Kotlin Multiplatform week-based date and time utilities.
- `axpclient` and `mithfclient`: Kotlin Multiplatform salary-system integrations.
- `rest-api`: Kotlin/JVM Ktor server, persistence, and dependency injection.

`web-app` is a separate React/TypeScript frontend using Vite, not a Gradle subproject.
`buildSrc` contains shared Gradle conventions. The multiplatform modules currently configure a JVM target and a JDK 25
toolchain through `configureCommon()`; consult the build files for current requirements.

- Use the Gradle wrapper: `./gradlew build` builds the project and `./gradlew :rest-api:run` runs the server.
- Dependencies are largely managed in `gradle/libs.versions.toml`; strict dependency locking is enabled in the root
  build. When changing dependencies, update the affected locks deliberately.
- Shared multiplatform conventions configure Maven Local and Maven Central. Local artifacts can affect resolution;
  account for this when diagnosing dependency mismatches.
- For the frontend, run `npm ci` and `npm run build` in `web-app` when appropriate.