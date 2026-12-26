# Live-server tests

Specs that run Exams on a real Paper server and drive it with bots, using MCCitiesNetwork's plugwright
fork. They are a separate tier: `./gradlew build` and `./gradlew test` never start a server.

## Running

```
./gradlew plugwrightTestVault -PacceptMinecraftEula=true          # one environment
./gradlew plugwrightTest -PacceptMinecraftEula=true               # every environment, then the coverage check
./gradlew plugwrightTestVault -PacceptMinecraftEula=true -PtestFiles=flow,money   # some spec files
./gradlew plugwrightTestVault -PacceptMinecraftEula=true -PtestNames="forged"     # tests by name
```

- **`-PacceptMinecraftEula=true` is your agreement to the [Minecraft EULA](https://aka.ms/MinecraftEULA).**
  The server tasks refuse to start without it. Nothing in the repository accepts it for you.
- **Treasury** is not published, so its environment exists only when you name a built checkout of
  hibernia-economy: `-PtreasuryRelease=../hibernia-economy`. Treasury starts only beside Business,
  ChestShop and TreasuryAPI of the same release, so all four jars are installed, and each config is
  the jar's own with the database pointed at the test one. They need MariaDB, which the build starts
  in Docker (`mariadb:11.7`, in memory, on 127.0.0.1:33967) and removes when the build ends. Docker
  must be running.
- Node.js must be on the PATH. `npm install` in this folder once.
- `-PtestFiles` takes spec file names without `.spec.ts`; stress.spec.ts takes a few minutes and is
  worth running on its own: `-PtestFiles=stress`.

Each environment is one server under `generated/<environment>/run`, on ports of its own:

| Environment | Plugins | Port / RCON | What it shows |
|---|---|---|---|
| `vault` | Vault, EssentialsX, LuckPerms, PlaceholderAPI | 25965 / 25975 | Everything: the usual server |
| `bare` | Vault, EssentialsX | 25966 / 25976 | Rewards and placeholders without their plugins |
| `treasury` | Treasury, Business, ChestShop, TreasuryAPI, Vault, EssentialsX, LuckPerms, PlaceholderAPI | 25967 / 25977 | Treasury taking fees; payments off the main thread |
| `floodgate` | Vault, EssentialsX, Floodgate | 25968 / 25978 | Java players still get the dialog |
| `noeconomy` | none | 25969 / 25979 | Exams turns itself off |
| `vaultonly` | Vault | 25970 / 25980 | Exams turns itself off |

Paper is the build Exams compiles against (`e2e-paper-build` in the version catalog), pinned by
checksum. So is every plugin: its version, the site's id for it and its SHA-256 are in the catalog under
`e2e-` names. Each jar is downloaded once, into the Gradle cache.

## What runs after the specs

- **`checkE2eLog<Environment>`** reads that server's logs and fails on any warning or error from Exams
  that `fixtures/expected-log.yml` does not list, and on any stack trace through Exams' classes. The
  specs cause many warnings on purpose; each is listed there with its cause.
- **`checkE2eCoverage`**, after `plugwrightTest`, fails when a message of `messages.yml` is neither
  asserted by some spec nor listed in `fixtures/uncovered-messages.yml` with a reason. Messages
  only the Treasury specs can assert are listed there under `only-in`, and are not expected when
  the matrix runs without `-PtreasuryRelease`.

## Layout

| Path | Holds |
|---|---|
| `tests/*.spec.ts` | The specs, one file per area. `testIn([...])` at the top says which environments run it |
| `support/` | Helpers: exam blocks and dialogs (`exams.ts`), wording from `messages.yml` (`text.ts`), the console and the probe (`console.ts`), money, files, logs, stress sampling |
| `lib/dialogs.ts` | Reading and pressing Paper dialogs over the protocol, from homeland-security |
| `fixtures/exams/` | Exam files written for the tests. Never production exams: those hold the answer keys |
| `fixtures/server/` | `server.properties`: a flat, peaceful world |
| `../../e2eProbe/` | ExamsProbe, a test-only plugin: cancels Exams' events, sets statistics, locks the database, holds up Treasury's payments, pays through Vault, seeds attempts, reports ticks |
| `generated/` | Servers, logs, coverage and `stress-report.json`. Git-ignored |

## Writing a spec

- **Take wording from `messages.yml`** with `message(key, values)`, or `pattern(...)` when part of
  it varies. That is also what the coverage check counts.
- **Say "this did not happen" with `notLoggedNow` or `notReceived`**, never `expect(...).not`: the runner's
  negated matcher passes on its first look, whatever its timeout.
- **Bots are not operators** except to make or remove an exam block (`examBlock` does both). An
  operator has every `exams.exam.<id>` permission, which counts as a pass.
- **Pick answers by their text** (`answerAndFollow(player, dialog, 'Right')`): shuffled exams move
  them between letters.
- **One fresh lot per block** (`lot()`): the server and its exam blocks carry from test to test.
- **Aim with `aimAt` before a command that takes the block looked at** (`placeStone` does): in a slow tick
  the server runs a command before the look sent ahead of it. A break the server may refuse is `digInCreative`.
- **Spacing clicks**: Exams lets one block click per player through every 500 ms; `click` waits it out.
