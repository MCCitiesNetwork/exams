# Exams

Paper plugin for Minecraft 26.3, Java 25. Players take multiple-choice exams by right-clicking an exam block, pay a fee
to the exam's account, and on a pass get LuckPerms groups and permissions and run console commands. The repository is
open to the public, so nothing from the live server belongs in it, in commits, issues or pull requests.

## Commands

```
./gradlew build        # tests, Checkstyle and the shaded jar in platform/paper-plugin/build/libs/exams-paper-<version>.jar
./gradlew test         # every module's suite
./gradlew runServer    # a Paper server in run/; Exams turns itself off there without Vault or Treasury
./gradlew plugwrightTest -PacceptMinecraftEula=true   # live-server specs on every environment, then the log and coverage checks
./gradlew plugwrightTestVault -PacceptMinecraftEula=true -PtestFiles=flow,money       # one environment, some specs
```

Live-server tests (plugwright, our fork) are in `platform/paper-plugin/src/test/e2e`: its `README.md` says how to run
and write them, `TESTING.md` lists every case and what is checked only by hand. They are never part of `build`.
`-PacceptMinecraftEula=true` is the operator's agreement to the Minecraft EULA. The `treasury` environment exists only
with `-PtreasuryRelease=<a built hibernia-economy checkout>`: Treasury is unpublished and starts only beside Business,
ChestShop and TreasuryAPI of its release, so all four go in, with MariaDB in Docker. The `e2eProbe` source set is a
test-only plugin with `/examsprobe` commands that the specs use to cancel events, set statistics and hold the database.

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

- **`ExamConcludeEvent` fires for every ending** (cancel and abandon too) and carries an `OfflinePlayer`: an attempt kept
  through the grace time ends while its player is away.
- **A stop ends no attempt.** `ExamService.suspendAll` saves each open attempt to the `OpenAttempt` table (the drawn
  questions and answer orders, the progress, the time left) and the player carries on when they next join, with no new
  `ExamCommenceEvent`. The table holds every open attempt, written on start and on each answer and deleted in
  `conclude`, so after a crash the player carries on from their last answer, with the time left at that answer. An
  exam whose `ExamFingerprint` no longer matches, or that is gone, ends the attempt as `EXAM_CHANGED`: no cooldown, and
  the fee refunded whatever `refund-on-cancel` says. `AttemptFactory.restore` is the one place a saved attempt is checked.
- **The exam flow is `ExamService`, keyed by UUID behind small ports** (`ExamPlayers`, `ExamEvents`, `Delays`), so it is
  tested with fakes and no `Player`. The `Paper*`/`Bukkit*` classes, `ExamsPlugin`, `ExamsCommand`, `ExamListener` and
  `QuestionScreens` only run on a server and are verified by the live-server specs.
- **Work that leaves the main thread and must finish on it goes through `UnfinishedWork.track`** (payments, refunds,
  rewards before pass commands): the scheduler drops a disabled plugin's tasks. `onDisable` finishes that work after
  `suspendAll` and before the IO thread shuts down; a fee paid by then is refunded.
- **Timers go through `WallClockDelays`**: ticks can pass faster than 20 a second, and a time limit is in real seconds.
  They can also come late or not at all (an empty server pauses), so what acts on an attempt checks the clock too:
  `Attempt.expired`, and `Active.endedWhileAway` for the grace time, the one attempt a stop does end.
- **A delete from `OpenAttempt` and an insert into `ExamAttempt` that fail are tried again** (`FailedWrites`), and once
  more on a stop: a row left behind brings back an attempt that has ended, to be refunded or rewarded twice, and a lost
  one is a lost pass. `HistoryService` adds what is not yet written to what it reads.
- **A refund names the account `PaymentResult.Success.account()` gave for the charge**, never the exam's `fee-account`:
  the fee may have gone elsewhere. Treasury's is `#<account id>`, and `OpenAttempt.feeAccount` holds it.
- **Exams' own Treasury account may be one Treasury made.** A plugin that pays through Vault gets a SYSTEM account with
  its name, owned by `VAULT_ACCOUNT_OWNER`, and SYSTEM names are unique: servers that ran 1.x have an `Exams` account
  already, so it is looked up under that owner too before one is created.
- **A fee account Vault refuses does not stop the exam**, as in 1.x: the fee goes to no account, with one warning per
  account. One that throws does stop it, and the player is paid back.
- **A message set to `''` is off**, so `ConfigFiles` fills in only keys that are missing (`mergeFrom` would
  refill it), `MessageLoading` keeps it (`MessageContainer.load` skips it, and the key would show), and every chat message
  goes through `Chat.send`, which does not send it (it would show as an empty line).
- **Breaking an exam block is decided at `HIGH` and recorded at `MONITOR`**: another plugin can stop the break between.
- **Exam blocks change only through `ExamBlockService`**, which asks other plugins through the `ExamBlockEvents` port
  first, so the command and the break listener only turn its results into messages.
- **The economy provider is asked for at each payment** (`ExamsPlugin.economy`), never kept: a reload replaces it, so
  accounts, and Vault's economy plugin, are looked up again. A reload never switches between Treasury and Vault.
- **A fee is rounded to cents once, when the exam file is read** (`ExamDefinition`); nothing after rounds it again.
- **A pass is a recorded pass or the `exams.exam.<id>` permission** (`ExamPasses`): passes from 1.x exist only as the
  permission.
- **An attempt is concluded once:** removing it from `ExamService.active` is the gate, and a timer acts only on the
  attempt it was scheduled for. Every ending of an open attempt goes through `conclude`; a saved one that cannot carry
  on ends in `cancelChanged`. What both must do is in `recordEnd`.
- **Optional plugins** (Treasury, Vault, LuckPerms, PlaceholderAPI, Floodgate) are named only in their own classes and
  reached through static factories that return Exams' interfaces. `ExamsPlugin` must never name one of their types.
- **Text anyone reads is in `messages.yml`**, with a constant in `MessageKeys`; `MessageKeysTest` checks both ways.
  Runtime values go in with `MessageContainer.value`. Exam-file text (names, questions, answers) goes through
  `ExamText.of` and in with `markup`: it is parsed with no placeholders, because answers hold command syntax such as
  `/find <item>`. PlaceholderAPI's `%...%` in it are filled for the player by `ExamText.fill` when a question is shown,
  each value escaped.
- **A number an operator mistyped is refused, never read as 0** (`ExamDefinitionParser.number`): 0 means free, no limit
  or everyone. Configurate's `getInt` and `getDouble` give 0 for text.
- **Permissions** are constants on `ExamsPermissions`, declared in `paper-plugin.yml`; `PermissionsTest` compares them.
- **Threads:** one IO thread (`ExamsPlugin.io`) for SQLite and files. SQLite takes one writer, and `HistoryService`
  relies on its tasks running in order. Treasury's calls have a thread of their own (`ExamsPlugin.payments`), since one
  that hangs must not hold up the database. `onDisable` saves open attempts (`suspendAll`) before it shuts that thread down.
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
  Treasury calls run on the payments thread.
- **Exam files keep 1.x's snake_case keys** (`min_pass_score`, `take_cmds`, `pass_cmds`) beside the new kebab-case
  ones, so existing exam files load unchanged. `responses` pair with questions by position, as in 1.x, not by key.
- **`shuffle-answers` is opt-in per exam**, and a question can pin its order with `shuffle: false`: many exams have
  "All of the above" answers.
- **Test fixtures are written by hand.** The production exams are not in the repository; they hold the answer keys.
- **Configurate's `getString(null)` throws**, so `ExamDefinitionParser` reads a fallback key explicitly instead of
  passing a nullable default.
