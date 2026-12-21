# Exams

Paper plugin for Minecraft 26.3, Java 25. Players take multiple-choice exams by right-clicking an exam block, pay a fee
to the exam's account, and on a pass get LuckPerms groups and permissions and run console commands. The repository is
private.

## Commands

```
./gradlew build        # tests, Checkstyle and the shaded jar in platform/paper-plugin/build/libs/exams-paper-<version>.jar
./gradlew test         # every module's suite
./gradlew runServer    # a Paper server in run/; Exams turns itself off there without Vault or Treasury
```

The version is in `gradle.properties`, every other version in `gradle/libs.versions.toml`. Shaded libraries are relocated
in `buildSrc/src/main/kotlin/exams-shared-relocation.gradle.kts`.

## Modules

| Module | Holds | Published |
|---|---|---|
| `api` | `ExamAttempt`, `AttemptOutcome` and the four events, for other plugins | yes, as `exams-api` |
| `core` | No Paper types: exam files, attempts, requirements, history, SQLite storage | no |
| `platform:paper-plugin` | Everything that needs a server, by feature under `com.minecraftcitiesnetwork.exams.paper` | no |

In `paper`: `config` (files), `economy` (Treasury, Vault), `reward` (LuckPerms), `block` (exam blocks), `history`
(records, PlaceholderAPI), `screen` (dialogs, Bedrock forms), `exam` (the flow), `command`, `i18n`.

## Rules

- **The exam flow is `ExamService`, keyed by UUID behind small ports** (`ExamPlayers`, `ExamEvents`, `Delays`), so it is
  tested with fakes and no `Player`. The `Paper*`/`Bukkit*` classes, `ExamsPlugin`, `ExamsCommand`, `ExamListener` and
  `QuestionScreens` only run on a server and are verified by hand.
- **Exam blocks change only through `ExamBlockService`**, which asks other plugins through the `ExamBlockEvents` port
  first, so the command and the break listener only turn its results into messages.
- **A fee is rounded to cents once, when the exam file is read** (`ExamDefinition`); nothing after rounds it again.
- **A pass is a recorded pass or the `exams.exam.<id>` permission** (`ExamPasses`): passes from 1.x exist only as the
  permission.
- **An attempt is concluded once:** removing it from `ExamService.active` is the gate, and a timer acts only on the
  attempt it was scheduled for. Keep every ending going through `conclude`.
- **Optional plugins** (Treasury, Vault, LuckPerms, PlaceholderAPI, Floodgate) are named only in their own classes and
  reached through static factories that return Exams' interfaces. `ExamsPlugin` must never name one of their types.
- **Text anyone reads is in `messages.yml`**, with a constant in `MessageKeys`; `MessageKeysTest` checks both ways.
  Runtime values go in with `MessageContainer.value`. Exam-file text (names, questions, answers) goes through
  `ExamText.of` and in with `markup`: it is parsed with no placeholders, because answers hold command syntax such as
  `/find <item>`.
- **Permissions** are constants on `ExamsPermissions`, declared in `paper-plugin.yml`; `PermissionsTest` compares them.
- **Threads:** one IO thread (`ExamsPlugin.io`). SQLite takes one writer, and `HistoryService` relies on its tasks
  running in order. `onDisable` abandons open attempts before it shuts that thread down.
- **sqlite-jdbc is not bundled.** Paper ships it on the server classpath, and its native library binds to the
  `org.sqlite` class names, so a relocated copy cannot connect. Keep it `testRuntimeOnly` and keep the catalog version
  at the one Paper ships (`run/libraries/org/xerial/sqlite-jdbc`).
- **A schema change** is a new `core/src/main/resources/sql/migrations/V<n>__*.sql` and its step in
  `ExamsSchemaMigrator`, and a mapper is registered by hand in `ExamsDatabase`.
- **The operator's files are never written once they exist.** New settings are found through `defaults/`.
- **Never commit** `run/`, production exam files, or `exams.tar.gz`: exam files hold the answer keys.

## Not as the playbook has it

- **`docs/` is git-ignored on purpose.** Specs and plans in `docs/superpowers/` stay local.
- **Vault calls run inline on the main thread** (`VaultEconomyProvider.blocking()` is false): Vault providers expect it.
  Treasury calls run on the IO thread.
- **Exam files keep 1.x's snake_case keys** (`min_pass_score`, `take_cmds`, `pass_cmds`) beside the new kebab-case
  ones, so existing exam files load unchanged. `responses` pair with questions by position, as in 1.x, not by key.
- **`shuffle-answers` is opt-in per exam**, and a question can pin its order with `shuffle: false`: many exams have
  "All of the above" answers.
- **Test fixtures are written by hand.** The production exams are not in the repository; they hold the answer keys.
- **Configurate's `getString(null)` throws**, so `ExamDefinitionParser` reads a fallback key explicitly instead of
  passing a nullable default.
