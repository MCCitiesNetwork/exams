# Exams

A Paper plugin for multiple-choice exams. A player right-clicks an exam block, pays the fee and answers the questions in
a dialog, or in a form on Bedrock. If they pass, they get LuckPerms groups and permissions, and the server runs any
console commands you set.

## Features

- **Exams survive a restart or crash.** The player carries on from the same question, with the same time left.
- **Harder to share answers.** Shuffle the answers, and draw a random set of questions for each attempt.
- **Time limits and retake waits**, set per exam.
- **Fees** go to an account you name. They are refunded if the player leaves while paying, or if the exam changed while
  the server was down.
- **Rewards** through LuckPerms: groups, permissions and track clearing.
- **Entry requirements:** earlier exams, permissions, statistics such as playtime, or any PlaceholderAPI value.
- **History** of every finished attempt, for players and staff.
- **Java dialogs and Bedrock forms**, with all the plugin's text in one file.
- **Events** for other plugins.

## Requirements

- Paper 26.3 and Java 25
- An economy: Treasury, or Vault with an economy plugin. Exams turns itself off without one. If both are installed, it
  uses Treasury.

Optional:

| Plugin | Used for |
|---|---|
| LuckPerms | `rewards` in exam files. Without it a pass still runs `pass_cmds`, but grants nothing |
| PlaceholderAPI | Placeholders in exam text and commands, and the `%exams_...%` placeholders |
| Floodgate | Forms for Bedrock players |

## Install

1. Put `exams-paper-<version>.jar` from the [releases page](https://github.com/MCCitiesNetwork/Exams/releases) in
   `plugins/` and restart. The `exams-api` jar is for developers and does not go on the server.
2. Add your exams to `plugins/Exams/exams/`. `example.yml` is there to copy from.
3. Run `/exams reload`.
4. Look at a block and run `/exams create <exam id>`.

Upgrading from 1.x? Read the [2.0.0 release notes](https://github.com/MCCitiesNetwork/Exams/releases/tag/v2.0.0) first,
and back up `plugins/Exams`.

## Writing an exam

Each top-level key in a file under `exams/` is an exam id. Exam blocks and past passes refer to that id, so do not
change it once the exam is in use.

```yaml
driver:
  meta:
    name: "<gold>Driver's Licence"
    min_pass_score: 80
    cost: 50
    fee-account: "GovEducation"
    shuffle-answers: true
  rewards:
    add-groups: ["driver"]
  pass_cmds:
    - "broadcast %player_name% can drive!"
  responses:
    0: 1
    1: 2
  questions:
    0:
      question: "Which side of the road do you drive on?"
      response:
        0: "Left"
        1: "Right"
    1:
      question: "Where may you park?"
      shuffle: false
      response:
        0: "In a parking lot"
        1: "On your own plot"
        2: "Both of the above"
```

`responses` holds the right answer to each question, counted from 0. They are matched to `questions` by position, so keep
both lists in the same order.

Settings under `meta`:

| Key | If left out | Meaning |
|---|---|---|
| `name` | empty | Name shown to players. Takes MiniMessage |
| `min_pass_score` | 100 | Percentage needed to pass. 0 passes everyone |
| `cost` | 0 | Fee, taken at the start |
| `fee-account` | see below | Government account or player that gets the fee |
| `refund-on-cancel` | `false` | Give the fee back on `/exams cancel` |
| `need` | none | Ids of exams that must be passed first |
| `questions-per-attempt` | all | Draw this many questions at random |
| `shuffle-answers` | `false` | Show answers in a new order each attempt. Set `shuffle: false` on a question to keep its order |
| `retake-cooldown-seconds` | none | Wait after an attempt that is not passed |
| `time-limit-seconds` | none | Time allowed. Running out counts as a fail |
| `predicates` | none | Permission, statistic or placeholder a player needs to start |

With Treasury, a fee with no `fee-account` goes to the `treasury-account` in `config.yml`.

`rewards` takes `add-groups`, `remove-groups`, `clear-tracks` and `permissions`. `take_cmds` run when the exam starts and
`pass_cmds` after a pass, once the rewards are in place.

An exam with a mistake in it is skipped, and one with a mistake in `predicates` loads but cannot be started. The console
says what is wrong.

### Passes and retakes

A player can take an exam again after passing it. A pass is recorded for good and also grants `exams.exam.<id>`. `need`
accepts either one, so taking away the permission does not undo a recorded pass. To be able to withdraw a qualification,
check for its group instead:

```yaml
predicates:
  permission:
    required-nodes: ["group.solicitor"]
    inclusive: true
    error-message: "<red>You need to be a Solicitor."
```

`inclusive: true` means every listed node is needed; `false` means any one of them.

## Commands

| Command | Permission | Default |
|---|---|---|
| `/exams <letter>` | `exams.command.answer` | everyone |
| `/exams show` | `exams.command.show` | everyone |
| `/exams cancel` | `exams.command.cancel` | everyone |
| `/exams list` | `exams.command.list` | everyone |
| `/exams history` | `exams.command.history` | everyone |
| `/exams history <player>` | `exams.command.history.others` | op |
| `/exams create <exam>` | `exams.command.create` | op |
| `/exams remove` | `exams.command.remove` | op |
| `/exams reload` | `exams.command.reload` | op |

`/exams remove` deletes the block itself, not only its link to the exam. `exams.command.remove` also lets a player
remove an exam block by breaking it.

## Configuration

| File in `plugins/Exams/` | Holds |
|---|---|
| `config.yml` | Settings, each explained in the file |
| `messages.yml` | All text players see. Set a message to `''` to turn it off |
| `exams/` | Exam files |
| `exams.db` | Exam blocks, past attempts and exams in progress |
| `defaults/` | The current version's default files, for finding new settings after an update |

`disconnect-grace-seconds` is 0 by default: a player who disconnects loses the exam and the fee. Set it to something like
300 to let them come back. A server restart does not end an exam either way.

`/exams reload` does not switch between Treasury and Vault. Restart for that.

## Placeholders

| Placeholder | Value |
|---|---|
| `%exams_passed_<id>%` | `true` or `false` |
| `%exams_best_<id>%` | Best score, as a whole percentage |
| `%exams_attempts_<id>%` | Number of attempts |
| `%exams_cooldown_<id>%` | Seconds until a retake is allowed |

They are empty for offline players.

## API

```kotlin
repositories {
    maven("https://maven.minecraftcitiesnetwork.com/releases")
}

dependencies {
    compileOnly("com.minecraftcitiesnetwork:exams-api:2.0.0")
}
```

The events are in `com.minecraftcitiesnetwork.exams.api.event`:

| Event | When | Cancellable |
|---|---|---|
| `ExamCommenceEvent` | An exam is about to start. Cancelling refunds the fee | yes |
| `ExamConcludeEvent` | An attempt ended in any way: check `outcome()`. The player may be offline | no |
| `ExamBlockCreateEvent` | An exam block is about to be made | yes |
| `ExamBlockRemoveEvent` | An exam block is about to be removed | yes |

## Development

```
./gradlew build       # tests, Checkstyle and the plugin jar, in platform/paper-plugin/build/libs/
./gradlew runServer   # a test server in run/. Add an economy to run/plugins/ first
```

`CLAUDE.md` covers the module layout and the rules the code keeps. The live-server tests have
[their own README](platform/paper-plugin/src/test/e2e/README.md).

To release, set `version` in `gradle.properties`, merge to `dev`, and publish a GitHub release tagged `v<version>`. That
publishes `exams-api` to Maven.

Never commit real exam files, or paste them into an issue: they contain the answers.

## Licence

[MIT](LICENSE)
