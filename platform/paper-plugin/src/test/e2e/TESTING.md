# What the live-server tests cover

Every behaviour of Exams that needs a server, the spec that shows it, and what is checked only by
hand. The unit suite (`./gradlew test`) covers the rules underneath; this is what a server adds:
real events, the scheduler, Brigadier, dialogs on the wire, Vault, Treasury, LuckPerms,
PlaceholderAPI, SQLite on disk, restarts.

Two checks keep this honest:

- `checkE2eCoverage` fails when a message of `messages.yml` is asserted by no spec and not exempt
  in `fixtures/uncovered-messages.yml`.
- `checkE2eLog<Environment>` fails on any warning or error from Exams that `fixtures/expected-log.yml`
  does not list with its cause.

Environments: **V** vault, **B** bare, **F** floodgate, **T** treasury, **N** noeconomy and vaultonly.

## Start and files

| Case | Spec | Env |
|---|---|---|
| Enables, names the economy, counts the exams | boot | V B T |
| Each broken exam skipped with its reason; the rest load | boot | V |
| A file that is not YAML skipped whole | boot | V |
| A duplicate id: the first file's wins | boot, commands | V |
| A `.yaml` file is not read | commands | V |
| Requirements that cannot be checked warned about, by path | boot | V |
| A prerequisite no exam has warned about | boot | V |
| No warning about rewards with LuckPerms; one per exam without | boot, environments | V B |
| No economy, or Vault with none behind it: Exams turns itself off, `/exams` is gone | environments | N |
| Floodgate found; Java players still get the dialog | environments | F |
| Treasury beside a Vault economy takes the fees; its account made once | treasury | T |
| A 1.x `triggers.json` imported once, bad entries skipped, renamed | lifecycle | V |
| A 1.x `signs.json` imported the same way | lifecycle | V |
| A `signs.json` left beside `triggers.json` is never imported | unit only | |
| An empty `triggers.json` or `signs.json` counts as no exam blocks, with a warning | unit only | |
| A `triggers.json` that is not JSON stops Exams and is left in place | lifecycle | V |
| 5,000 imported blocks: start time, and a click among them | stress | V |

## Commands and permissions

| Case | Spec | Env |
|---|---|---|
| `/exams` and `/exam`: usage | commands | V |
| `/exams list`: every exam, ordered by id, fees with separators, names rendered | commands | V |
| The console: list works, every player command says players only | commands | V |
| Answer, show, cancel with no exam open | commands | V |
| A player's staff commands, and `history <player>`, refused by Brigadier | commands | V |
| `create`: unknown exam, nothing in reach (sky, too far), suggestions | commands | V |
| `remove` on a plain block | commands | V |
| `reload`: count; with an exam file added; with none; with the folder gone (example comes back) | commands, lifecycle | V |
| `reload` of a broken config keeps the old settings | lifecycle | V |
| `reload` of messages.yml rewords at once; a missing key comes from the defaults | lifecycle | V |
| A message set to `''` is not sent, not even as an empty line | lifecycle | V |
| A config missing a setting warns and uses the default | lifecycle | V |
| An open attempt survives a reload | commands | V |

## Exam blocks

| Case | Spec | Env |
|---|---|---|
| Create fires the event with player, exam and position | blocks | V |
| A block that starts one exam cannot start another | blocks | V |
| Another plugin cancels create: no block | blocks | V |
| Remove by command removes the block and its row | blocks | V |
| Another plugin cancels remove, by command and by breaking | blocks | V |
| Another plugin stops the break after Exams allowed it: the block still works | blocks | V |
| An operator breaking it removes it; a player cannot break it | blocks | V |
| A click does not place what is in either hand | blocks | V |
| A block whose exam is gone says so | blocks | V |
| Another plugin refuses the click: no exam, no fee | blocks | V |
| An id with an apostrophe, an accent and a space | blocks | V |
| A block that cannot be stored is undone and reported | database | V |
| Blocks survive a restart | lifecycle | V |

## Taking an exam

| Case | Spec | Env |
|---|---|---|
| Dialog: title, prompt, answers by letter, footer, buttons, Save & Exit sends nothing | flow | V B F T |
| Pass, fail, at the mark and one under it; pass mark 0; a percent sign on the mark | flow | V B F T |
| Events: commence with the question count; conclude with outcome, score, answered | flow | V B F T |
| `/exams <letter>` either case; `/exams answer <letter>` | flow | V B F T |
| A letter the question does not have, many shapes of one | flow | V B F T |
| `/exams show` reopens the current question; a second click does too, without a restart | flow | V B F T |
| Already taking another exam | flow | V B F T |
| A stale press on an answered question is ignored | flow | V B F T |
| Forged clicks: bad index, other question, overflow, malformed, other namespaces | flow | V B F T |
| A forged click with no exam open | flow | V B F T |
| Two clicks within 500 ms count once; a storm of 200 opens one exam | flow, stress | V B F T |
| Cancel: ends, closes the screen, no score, restart from question 1 | flow | V B F T |
| Another plugin cancels commence | flow | V B F T |
| Another plugin kicks the player during commence: abandoned, nothing left open | flow, treasury | V B F T |
| 26 answers A–Z; a one-answer question | flow | V B F T |
| MiniMessage in exam text; `/find <item>` and `<prefix>` shown as written; a broken tag raw | flow | V B F T |
| A 1.x file: positional responses | flow | V B F T |
| `%placeholders%` filled in the name, question and answers; a lone `%` left alone | flow | V B F T |
| Tags in a placeholder's value do nothing; its `§` colours show | unit only | |
| Leaving with no grace time abandons at once | flow | V B F T |

## Time, pools, cooldowns, prerequisites

| Case | Spec | Env |
|---|---|---|
| Time limit announced, shown on each question, counting down | timing | V |
| Time-out closes the dialog and scores what was answered; a late press answers nothing | timing | V |
| Minutes and seconds; days, hours and minutes | timing | V |
| A limit keeps to real time while the server ticks faster | timing | V |
| Cooldown after a fail; after a cancel; none after a pass | timing | V |
| Prerequisites listed by name, a fail is not a pass, met one by one | timing | V |
| A prerequisite's permission counts, as 1.x passes do | timing | V |
| Without LuckPerms a recorded pass still counts | environments | B |
| Pool: three distinct questions of six, numbered of three | timing | V |
| Shuffle moves answers between attempts; a pinned question keeps its order | timing | V |
| No shuffle: file order every time | timing | V |

## Requirements

| Case | Spec | Env |
|---|---|---|
| Permission, all nodes: the exam's own message with the prefix | requirements | V |
| Permission, any node: the shipped message | requirements | V |
| An operator meets a permission requirement | requirements | V |
| Statistic greater than, strictly; 1.x `%placeholders%` in the message | requirements | V |
| Statistic less than, with the operator worded | requirements | V |
| Play time worded as a duration | requirements | V |
| A typed statistic, an unknown operator, an unknown kind: one "misconfigured" each | requirements | V |
| Placeholder through PlaceholderAPI, met and not met | requirements | V |
| A placeholder no expansion knows never passes | requirements | V |
| Without PlaceholderAPI a placeholder requirement cannot be checked | environments | B |
| A value that is not a number, an empty `required-nodes`: misconfigured, not met by everyone | boot | V |
| Several failing: each listed, in file order | requirements | V |
| Requirements before any fee | money | V |

## Fees

| Case | Spec | Env |
|---|---|---|
| Not enough: the fee named, nothing taken | money, treasury | V T |
| Exactly enough; taken once, not again on a second click | money | V |
| Rounded when read: shown and charged the same; under a cent is free | money | V |
| Thousands separators | money, treasury | V T |
| A named account receives it; refund on cancel takes it back | money, treasury | V T |
| 1.x `administrator`; not refunded on cancel says so | money | V |
| An account the economy lacks: the exam starts, warned once; with Vault the fee goes to no account, with Treasury to Exams' own | money, treasury | V T |
| A refund the account can no longer pay: the player and staff told | money, treasury | V T |
| A time-out keeps the fee even when cancel would refund | money | V |
| Cancelling after the limit, before a late timer: a time-out | unit only | |
| Vault fails half way through a payment: put back, or logged with who and how much | unit only | |
| Vault built for another version: the click fails, the next is not stuck on "still going through" | unit only | |
| Paid through Treasury, refunded after a fall back to Vault: the player is paid, staff told | unit only | |
| Treasury: a refund comes from the account paid, though its name now leads elsewhere | unit only | |
| Cancelled by another plugin: refunded, and told so | money | V |
| `reload` with another `treasury-account`: fees go there | treasury | T |
| `treasury-account` names the account Treasury made when the plugin paid through Vault: used, none made | treasury | T |
| `reload` looks fee accounts up again (Treasury refuses a government account with a known player's name, so no spec can) | unit only | |
| Leaving a paid exam abandons it and keeps the fee | money | V |
| A payment that hangs holds up no database work | treasury | T |
| `reload` looks Vault's economy up again | unit only | |
| A second click while paying: "still going through", charged once | treasury | T |
| Leaving while paying: refunded, no exam | treasury | T |
| The server stops while a fee is being taken: refunded before it is down | treasury | T |

## Rewards and commands

| Case | Spec | Env |
|---|---|---|
| A pass adds groups and permissions, removes groups, clears a track | rewards | V |
| Pass commands run after the rewards: the first sees the new group | rewards | V |
| Name and UUID filled; PlaceholderAPI filled; a leading slash dropped | rewards | V |
| A command no plugin has warned about; the rest run | rewards | V |
| A command whose placeholder throws is logged; the rest run | unit only | |
| The server stops while rewards are being granted: the pass commands still run | unit only | |
| An unknown group and an unknown track warned about | rewards | V |
| A fail grants nothing, runs no pass command; `[""]` runs nothing | rewards | V |
| Rewards outlive a rejoin | rewards | V |
| A proxy and other servers are told of the rewards through LuckPerms' messaging | unit only | |
| Without LuckPerms or PlaceholderAPI: commands run, name and UUID filled, the rest left as written | environments | B |

## Placeholders and history

| Case | Spec | Env |
|---|---|---|
| Before any attempt; after a fail then a pass; read back from the database the same | placeholders | V |
| Cancelled and abandoned attempts count, without a best | placeholders | V |
| Cooldown counts down in seconds | placeholders | V |
| The exam's permission reads as passed | placeholders | V |
| Unknown exam empty; malformed left alone; an offline player empty | placeholders | V |
| History empty; newest first with each outcome; the last ten only | history | V |
| Another player's, as an operator, online or gone; an unknown name | history | V |
| An exam since removed shows its id | history | V |
| A history read that fails says so | database | V |

## Leaving, restarts and a failing database

| Case | Spec | Env |
|---|---|---|
| Grace time: back in time carries on at the same question | lifecycle | V |
| 1.x's `delay-exam-cancellation-on-disconnect` still gives five minutes, with a warning | lifecycle | V |
| Grace time: away past it abandons, and the event fires for the offline player | lifecycle | V |
| Grace time: back past it on a server that hardly ticks, abandoned | lifecycle | V |
| The server stops after the grace time is over, its timer late: abandoned | unit only | |
| Grace time starts over on each leave | lifecycle | V |
| A time limit runs out while away | lifecycle | V |
| A stop ends nothing: the attempt carries on at the same question, earlier answers counted; history survives | lifecycle | V |
| A time limit is paused while the server is down | lifecycle | V |
| An exam changed while down: ended as `EXAM_CHANGED`, the fee refunded though the exam does not refund cancels | lifecycle | V |
| An exam changed while down starts no cooldown | unit only | |
| An attempt waits through two restarts for its player | lifecycle | V |
| A crash (no `onDisable`) resumes from the last answer | unit only | |
| A saved attempt that cannot be read is warned about, cancelled and refunded | unit only | |
| Records that could not load at the join are asked for again by a click | database | V |
| An ended attempt that could not be deleted is deleted later, and does not come back after a restart | database | V |
| A finished attempt that could not be saved counts at once and is saved later | database | V |
| An attempt that cannot be saved is warned about with what it was | database | V |

## Load

stress.spec.ts, on the vault server. It writes `generated/stress-report.json`. The probe records
every tick's length, so each measurement covers exactly its own window: the average and the
slowest tick between samples, not Bukkit's last 100 ticks. Each crowd is measured from the moment
all 40 bots have joined, so login cost is not charged to Exams. The join control below measures the
logins themselves. Limits: average tick under 50 ms in every sample window, no tick over 250 ms
(the length of a blocking database or network call on the main thread).

| Case | Asserts |
|---|---|
| 40 players at one exam block at once | every attempt concluded once; dialog p95 under 2 s |
| 40 players paying through Vault at once | each charged once |
| 40 players × 5 attempts back to back | every attempt read back from the database after a rejoin |
| 200 clicks from one player in 2 s | one exam opened |
| 210,000 attempts in the database, 10,000 for one player | records load and history under 2 s |
| 5,000 exam blocks imported at start | a click among them opens the exam |
| 40 players join with Exams on, then 40 with it disabled | Exams adds no stall beyond what the logins cost without it |

The join control runs after an unmeasured batch of 40 joins. Without it, the first measured batch
pays for warming the login path, and Exams looked three times as costly as it is.

## Findings still open

Behaviour the specs pin as it is today, which is worth changing:

- **"Imported 1 exam blocks from 1.x"**: no singular form.
- **Vault through EssentialsX pays a named fee account only once that player has joined.** Until
  then the fee goes to no account, with one warning, and the exam starts as in 1.x (money.spec.ts).
- **A cancelled attempt keeps its partial score in history**: half the questions answered shows
  50%, beside an outcome of cancelled (history.spec.ts).
- **Console commands whose reply is asynchronous** (`/exams history`, `/exams reload`) answer an
  RCON console with nothing; the in-game reply is unaffected.

Fixed because of these tests: a records load that failed at a join was never tried again; a
`triggers.json` that is not JSON was reported as a database problem; the conclude event never fired for an attempt that ended while its
player was away (it now carries an `OfflinePlayer`), and a misleading "Vault has not registered its
API" warning when Vault had no economy plugin behind it.

## Checked by hand

- **Bedrock forms.** A bot speaks Java Edition only, so Floodgate's forms (`bedrock.*` in
  messages.yml) are checked with a Bedrock client through Geyser: the title on one line, answers
  on buttons, answers listed when one is longer than `bedrock-button-max-length`, closing the
  form to pause, `/exams show` to reopen, the form closing on `/exams cancel` and when the time is up.
- **A dialog shown during the join.** The specs see the server send it. Whether a real client
  keeps a dialog sent while it is still joining is checked by hand.
