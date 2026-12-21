import { expect } from '@plugwright/runner';
import { ENVIRONMENTS, testIn } from '../support/envs.js';
import { message } from '../support/text.js';
import { answerAndFollow, answerLast, click, examBlock, open } from '../support/exams.js';
import { probe } from '../support/console.js';
import { loggedNow } from '../support/log.js';
import { lot, placeStone, sleep, standBefore } from '../support/world.js';
import { forgetDialogs, nextDialog } from '../lib/dialogs.js';

const test = testIn([ENVIRONMENTS.vault]);

/**
 * The probe holds an exclusive lock on exams.db from outside Exams. SQLite then refuses Exams'
 * reads and writes once its 3 second busy timeout runs out: the paths a failing database takes.
 * Each test waits for its own lock to be released, so the next starts on a working database.
 */
const LOCKED = { requires: { consoleOutput: 'full' as const }, timeout: 90_000 };

async function lock(server: Parameters<typeof probe>[0], seconds: number): Promise<void> {
    await probe(server, `lockdb ${seconds}`);
    await loggedNow(server, 'PROBE lockdb held');
}

async function released(server: Parameters<typeof probe>[0]): Promise<void> {
    await loggedNow(server, 'PROBE lockdb released', 60_000);
    // Let the IO thread work through what queued behind the lock.
    await sleep(4000);
}

test('an exam block that cannot be stored is not kept, and the operator is told', LOCKED, async ({ player, server }) => {
    const at = lot();
    await player.makeOp();
    await placeStone(player, at);
    await lock(server, 8);
    player.chat('/exams create smoke');
    await expect(player).toHaveReceivedMessage(message('common.error'), { timeout: 10_000 });
    await loggedNow(server, new RegExp(`Could not store the exam block at .*${at.x}.*`));
    await released(server);
    await player.deOp();
    forgetDialogs(player.bot);
    const shown = nextDialog(player.bot, 2000).then(() => true, () => false);
    await click(player, at);
    expect(await shown).toBe(false);
    // And it can be made again now the database works.
    await player.makeOp();
    await standBefore(player, at);
    player.chat('/exams create smoke');
    await expect(player).toHaveReceivedMessage(message('block.created', { exam: 'Smoke Test' }));
});

test('an attempt that cannot be saved is warned about with what it was', LOCKED, async ({ player, server }) => {
    const at = await examBlock(player, 'smoke', 'Smoke Test');
    const first = await open(player, at);
    // Three writes queue behind the lock, each failing after SQLite's busy wait: the open
    // attempt saved on the first answer, its deletion when it ends, and the record.
    await lock(server, 14);
    await answerLast(player, await answerAndFollow(player, first, 'Right'), 'Right');
    // The player hears the result at once: saving it is not on their path.
    await expect(player).toHaveReceivedMessage(message('result.passed', { exam: 'Smoke Test' }));
    await loggedNow(server, /Could not save the open attempt at smoke by [0-9a-f-]{36} \(question 2\), so a restart would lose it/, 10_000);
    await loggedNow(server, /Could not delete the saved attempt of [0-9a-f-]{36}, so it may come back after a restart/, 10_000);
    await loggedNow(server, /Could not save an attempt at smoke by [0-9a-f-]{36} \(PASSED, 100\.0%\)/, 10_000);
    await released(server);
});

test('a history that cannot be read says something went wrong', LOCKED, async ({ player, server }) => {
    await lock(server, 8);
    player.chat('/exams history');
    await expect(player).toHaveReceivedMessage(message('common.error'), { timeout: 10_000 });
    await loggedNow(server, /Could not read the exam history of [0-9a-f-]{36}/);
    await released(server);
    player.chat('/exams history');
    await expect(player).toHaveReceivedMessage(message('history.empty', { player: player.username! }));
});

test('records that cannot be loaded at join keep exams closed until the player joins again', LOCKED,
    async ({ player, server, createPlayer }) => {
        const at = await examBlock(player, 'second', 'Second Exam');
        await lock(server, 8);
        const late = await createPlayer();
        await loggedNow(server, /Could not load the exam records of [0-9a-f-]{36}/, 10_000);
        await click(late, at);
        await expect(late).toHaveReceivedMessage(message('start.records-loading'));
        await released(server);
        // The load is not tried again by itself.
        late.clearMessages();
        await click(late, at);
        await expect(late).toHaveReceivedMessage(message('start.records-loading'));
        await late.rejoin();
        await sleep(1000);
        expect((await open(late, at)).title).toBe('Second Exam - Question 1 / 1');
    });
