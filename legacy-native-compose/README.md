# Earlier native version (not built)

This is the previous Jetpack Compose version of the app, kept only for reference. It is **not** part of the Gradle
build and nothing in the current app depends on it.

It was replaced because its screens were a different design from the website. The current app shows the website
itself inside a WebView so the two always look and behave the same.

| File / folder | What it was |
|---|---|
| `app/src/` | Kotlin sources, resources, tests and assets of the Compose app |
| `app/build.gradle.kts`, `proguard-rules.pro` | Its module build files |
| `root.build.gradle.kts`, `libs.versions.toml` | Its root build file and version catalog |
| `ARCHITECTURE.md` | How it was put together |

To bring it back, copy these files over the matching ones in the project root (and restore the Compose
dependencies from `libs.versions.toml`).
