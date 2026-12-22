import { expect } from '@plugwright/runner';
import type { PlayerWrapper } from '@plugwright/runner';
import { withLockedDatabase } from '../support/console.js';
import { ENVIRONMENTS, testIn } from '../support/envs.js';
import { restartWithPlayersOnline } from '../support/restart.js';
import { answerAndFollow, answerLast, click, examBlock, open, opensNothing } from '../support/exams.js';
import { loggedNow } from '../support/log.js';
import { historyRow, message, title } from '../support/text.js';
import { lot, placeStone, standBefore } from '../support/world.js';

const test = testIn([ENVIRONMENTS.vault]);

/** Each failing read or write waits out SQLite's busy timeout. */
const LOCKED = { timeout: 90_000 };

test('an exam block that cannot be stored is not kept, and the operator is told', LOCKED, async ({ player, server }) => {
    const at = lot();
    await player.makeOp();
    await placeStone(player, at);
    await withLockedDatabase(server, async () => {
        player.chat('/exams create smoke');
        await expect(player).toHaveReceivedMessage(message('common.error'), { timeout: 10_000 });
        await loggedNow(server, new RegExp(`Could not store the exam block at .*${at.x}.*`));
    });
    await player.deOp();
    await opensNothing(player, at);
    // And it can be made again now the database works.
    await player.makeOp();
    await standBefore(player, at);
    player.chat('/exams create smoke');
    await expect(player).toHaveReceivedMessage(message('block.created', { exam: 'Smoke Test' }));
});

test('an attempt that cannot be saved is warned about with what it was', LOCKED, async ({ player, server }) => {
    const at = await examBlock(player, 'smoke', 'Smoke Test');
    const first = await open(player, at);
    await withLockedDatabase(server, async () => {
        await answerLast(player, await answerAndFollow(player, first, 'Right'), 'Right');
        // The player hears the result at once: saving it is not on their path.
        await expect(player).toHaveReceivedMessage(message('result.passed', { exam: 'Smoke Test' }));
        // The attempt saved on the first answer, its deletion when it ended, and its line of history.
        await loggedNow(server, /Could not save the open attempt at smoke by [0-9a-f-]{36} \(question 2\), so a restart would lose it/, 10_000);
        await loggedNow(server, /Could not delete the saved attempt of [0-9a-f-]{36}, so it is tried again/, 10_000);
        await loggedNow(server, /Could not save an attempt at smoke by [0-9a-f-]{36} \(PASSED, 100\.0%\)/, 10_000);
    });
});

test('an attempt that ended while the database refused to delete it does not come back after a restart, and is in the history',
    { requires: { restart: true }, timeout: 180_000 }, async ({ player, server }) => {
        const at = await examBlock(player, 'smoke', 'Smoke Test');
        await open(player, at);
        await withLockedDatabase(server, async () => {
            player.chat('/exams cancel');
            await expect(player).toHaveReceivedMessage(message('cancel.cancelled'));
            await loggedNow(server, /Could not delete the saved attempt of [0-9a-f-]{36}, so it is tried again/, 10_000);
            await loggedNow(server, /Could not save an attempt at smoke by [0-9a-f-]{36} \(CANCELLED, 0\.0%\), so it is tried again/, 10_000);
        });
        // Not written yet, but known.
        player.chat('/exams history');
        await expect(player).toHaveReceivedMessage(historyRow('Smoke Test', 'cancelled', 0));
        await restartWithPlayersOnline(server);
        await player.rejoin();
        player.chat('/exams history');
        await expect(player).toHaveReceivedMessage(historyRow('Smoke Test', 'cancelled', 0));
        player.chat('/exams show');
        await expect(player).toHaveReceivedMessage(message('answer.not-taking-exam'));
    });

test('a history that cannot be read says something went wrong', LOCKED, async ({ player, server }) => {
    await withLockedDatabase(server, async () => {
        player.chat('/exams history');
        await expect(player).toHaveReceivedMessage(message('common.error'), { timeout: 10_000 });
        await loggedNow(server, /Could not read the exam history of [0-9a-f-]{36}/);
    });
    player.chat('/exams history');
    await expect(player).toHaveReceivedMessage(message('history.empty', { player: player.username! }));
});

test('records that could not be loaded at join are asked for again by a click', LOCKED,
    async ({ player, server, createPlayer }) => {
        const at = await examBlock(player, 'second', 'Second Exam');
        let late!: PlayerWrapper;
        await withLockedDatabase(server, async () => {
            late = await createPlayer();
            await loggedNow(server, /Could not load the exam records of [0-9a-f-]{36}/, 10_000);
        });
        await click(late, at);
        await expect(late).toHaveReceivedMessage(message('start.records-loading'));
        expect((await open(late, at)).title).toBe(title('Second Exam', 1, 1));
    });
