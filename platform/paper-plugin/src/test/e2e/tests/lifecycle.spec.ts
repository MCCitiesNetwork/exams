import { expect } from '@plugwright/runner';
import { ENVIRONMENTS, testIn } from '../support/envs.js';
import fs from 'node:fs';
import { historyRow, message } from '../support/text.js';
import { answerAndFollow, answerLast, click, examBlock, open, watchDialogsFromJoin } from '../support/exams.js';
import { probe } from '../support/console.js';
import { examsFile, withFile } from '../support/files.js';
import { loggedNow, notLoggedNow } from '../support/log.js';
import { lot, placeStone, sleep } from '../support/world.js';
import { forgetDialogs, nextDialog } from '../lib/dialogs.js';
import { LOADED_EXAMS } from '../support/fixtures.js';

const test = testIn([ENVIRONMENTS.vault]);

const FULL = { requires: { consoleOutput: 'full' as const } };
const RESTART = { requires: { consoleOutput: 'full' as const, restart: true }, timeout: 180_000 };

/** Reloads Exams from the console and waits until the reload has been applied. */
async function reload(server: Parameters<typeof probe>[0]): Promise<void> {
    await server.execute('exams reload');
    await sleep(1000);
}

function graceOf(seconds: number): (original: string | null) => string {
    return original => original!.replace(/^disconnect-grace-seconds: .*$/m, `disconnect-grace-seconds: ${seconds}`);
}

/**
 * Runs {@code body} with config.yml rewritten and reloaded, then puts the file back and reloads
 * again however the body ends, so a failure leaves no setting behind for the specs after it.
 */
async function withSettings(server: Parameters<typeof probe>[0], env: Parameters<typeof examsFile>[0], rewrite: (original: string | null) => string,
                            body: () => Promise<void>): Promise<void> {
    try {
        await withFile(examsFile(env, 'config.yml'), rewrite, async () => {
            await reload(server);
            await body();
        });
    } finally {
        await reload(server);
    }
}

test('with a grace time, a player who comes back in time carries on where they were', FULL, async ({ player, server, env }) => {
    watchDialogsFromJoin(player);
    await withSettings(server, env, graceOf(8), async () => {
        const at = await examBlock(player, 'smoke', 'Smoke Test');
        await answerAndFollow(player, await open(player, at), 'Right');
        forgetDialogs(player.bot);
        await player.rejoin();
        // Coming back shows the question they were on.
        const shown = await nextDialog(player.bot, 5000);
        expect(shown.title).toBe('Smoke Test - Question 2 / 2');
        await sleep(9000);
        // The grace timer was cancelled: the attempt is still open past the grace time.
        await notLoggedNow(server, `PROBE event conclude ${player.username} smoke ABANDONED`, 200);
        await answerLast(player, shown, 'Right');
        await expect(player).toHaveReceivedMessage(message('result.passed', { exam: 'Smoke Test' }));
    });
});

test('with a grace time, a player who stays away past it has the exam abandoned', FULL, async ({ player, server, createPlayer, env }) => {
    await withSettings(server, env, graceOf(3), async () => {
        const at = await examBlock(player, 'smoke', 'Smoke Test');
        await open(player, at);
        const name = player.username!;
        player.bot.quit();
        await loggedNow(server, `PROBE event conclude ${name} smoke ABANDONED`, 6000);
        const back = await createPlayer({ username: name });
        back.chat('/exams show');
        await expect(back).toHaveReceivedMessage(message('answer.not-taking-exam'));
    });
});

test('leaving again within the grace time starts the grace time over', FULL, async ({ player, server, env }) => {
    await withSettings(server, env, graceOf(4), async () => {
        const at = await examBlock(player, 'smoke', 'Smoke Test');
        await open(player, at);
        await player.rejoin();
        await sleep(2500);
        await player.rejoin();
        await sleep(2500);
        // Five seconds since the first leave, but less than four since the last: still open.
        await notLoggedNow(server, `PROBE event conclude ${player.username} smoke`, 200);
        const name = player.username!;
        player.bot.quit();
        await loggedNow(server, `PROBE event conclude ${name} smoke ABANDONED`, 7000);
    });
});

test('a time limit runs on while the player is away in the grace time', FULL, async ({ player, server, createPlayer, env }) => {
    await withSettings(server, env, graceOf(30), async () => {
        const at = await examBlock(player, 'timed', 'Timed');
        await open(player, at);
        const name = player.username!;
        player.bot.quit();
        await loggedNow(server, `PROBE event conclude ${name} timed TIMED_OUT`, 7000);
        const back = await createPlayer({ username: name });
        back.chat('/exams history');
        await expect(back).toHaveReceivedMessage(historyRow('Timed', 'timed-out', 0));
    });
});

test('a reload with a broken config keeps the settings it had, and says so', FULL, async ({ player, server, env }) => {
    await player.makeOp();
    await withFile(examsFile(env, 'config.yml'), () => 'block-max-distance: [not a number\n', async () => {
        player.chat('/exams reload');
        await expect(player).toHaveReceivedMessage(message('reload.failed'));
        await loggedNow(server, /Reload failed, so nothing has changed: /);
    });
    // Still working, on the old settings.
    const at = await examBlock(player, 'second', 'Second Exam');
    expect((await open(player, at)).title).toBe('Second Exam - Question 1 / 1');
});

test('a reload of messages.yml changes the wording at once; keys it lacks come from the defaults', FULL, async ({ player, env }) => {
    await player.makeOp();
    await withFile(examsFile(env, 'messages.yml'), original => original!.replace(/^ {2}usage: .*$/m, "  usage: '<prefix> Reworded usage.'")
        .replace(/^ {2}not-taking-exam: .*$/m, ''), async () => {
        player.chat('/exams reload');
        await expect(player).toHaveReceivedMessage(message('reload.done', { count: LOADED_EXAMS }));
        player.chat('/exams');
        await expect(player).toHaveReceivedMessage('EXAMS » Reworded usage.', { strict: true });
        player.chat('/exams show');
        await expect(player).toHaveReceivedMessage(message('answer.not-taking-exam'));
    });
    player.chat('/exams reload');
    await sleep(1000);
});

test('a config that lacks a setting is warned about and takes the default', FULL, async ({ player, server, env }) => {
    await player.makeOp();
    await withFile(examsFile(env, 'config.yml'), original => original!.replace(/^block-max-distance: .*$/m, ''), async () => {
        player.chat('/exams reload');
        await expect(player).toHaveReceivedMessage(message('reload.done', { count: LOADED_EXAMS }));
        await loggedNow(server, /config\.yml lacks these settings, so their defaults are used: block-max-distance/);
        player.chat('/exams remove');
        await expect(player).toHaveReceivedMessage(message('block.no-block', { distance: 5 }));
    });
    player.chat('/exams reload');
    await sleep(1000);
});

test('a reload that adds an exam file and removes another shows the new set', FULL, async ({ player, env }) => {
    await player.makeOp();
    const added = examsFile(env, 'exams', 'added.yml');
    await withFile(added, () => [
        'added:', '  meta:', '    name: "Added Later"', '  responses:', '    0: 0', '  questions:', '    0:',
        '      question: "Added"', '      response: { 0: "Right" }', ''].join('\n'), async () => {
        player.chat('/exams reload');
        await expect(player).toHaveReceivedMessage(message('reload.done', { count: LOADED_EXAMS + 1 }));
        player.chat('/exams list');
        await expect(player).toHaveReceivedMessage(message('list.row', { exam: 'Added Later', amount: '0.00' }));
    });
    player.clearMessages();
    player.chat('/exams reload');
    await expect(player).toHaveReceivedMessage(message('reload.done', { count: LOADED_EXAMS }));
});

test('with no exam files there are no exams; with no exams folder the example comes back', FULL, async ({ player, env }) => {
    await player.makeOp();
    const folder = examsFile(env, 'exams');
    const away = examsFile(env, 'exams.away');
    fs.renameSync(folder, away);
    try {
        fs.mkdirSync(folder);
        player.chat('/exams reload');
        await expect(player).toHaveReceivedMessage(message('reload.done', { count: 0 }));
        player.chat('/exams list');
        await expect(player).toHaveReceivedMessage(message('list.empty'));
        // A folder that is gone is a first start: the example is written, and only then.
        fs.rmSync(folder, { recursive: true, force: true });
        player.clearMessages();
        player.chat('/exams reload');
        await expect(player).toHaveReceivedMessage(message('reload.done', { count: 1 }));
        expect(fs.existsSync(examsFile(env, 'exams', 'example.yml'))).toBe(true);
        player.chat('/exams list');
        await expect(player).toHaveReceivedMessage(message('list.row', { exam: 'Example Exam', amount: '50.00' }));
    } finally {
        fs.rmSync(folder, { recursive: true, force: true });
        fs.renameSync(away, folder);
        player.chat('/exams reload');
        await sleep(1000);
    }
});

test('exam blocks, history and passes outlive a restart, and the stop abandons an attempt still open',
    RESTART, async ({ player, server, env }) => {
        const smoke = await examBlock(player, 'smoke', 'Smoke Test');
        const second = await examBlock(player, 'second', 'Second Exam');
        await answerLast(player, await open(player, second), 'Right');
        await expect(player).toHaveReceivedMessage(message('result.passed', { exam: 'Second Exam' }));
        // A grace time keeps the attempt open when the restart disconnects the bot first, so the
        // stop itself has to end it.
        const config = examsFile(env, 'config.yml');
        const original = fs.readFileSync(config, 'utf8');
        fs.writeFileSync(config, graceOf(600)(original));
        let restarted = false;
        try {
            await reload(server);
            await open(player, smoke);
            await server.restart({ whileStopped: async () => fs.writeFileSync(config, original) });
            restarted = true;
        } finally {
            // Whatever failed, the later specs must not inherit the grace time.
            fs.writeFileSync(config, original);
            if (!restarted) await reload(server);
        }
        // The probe is disabled before Exams on a stop, so the history is the proof.
        await player.rejoin();
        await sleep(1000);
        player.chat('/exams history');
        await expect(player).toHaveReceivedMessage(historyRow('Smoke Test', 'abandoned', 0));
        await expect(player).toHaveReceivedMessage(historyRow('Second Exam', 'passed', 100));
        // The blocks are still exam blocks.
        expect((await open(player, smoke)).title).toBe('Smoke Test - Question 1 / 2');
        player.chat('/exams cancel');
        await click(player, second);
        expect((await nextDialog(player.bot, 5000)).title).toBe('Second Exam - Question 1 / 1');
    });

test('a 1.x triggers.json is imported once at start, bad entries skipped, and renamed', RESTART, async ({ player, server, env }) => {
    const world = (await probe(server, 'world')).split(' ')[1];
    const a = lot();
    const b = lot();
    await player.makeOp();
    for (const at of [a, b]) await placeStone(player, at);
    const legacy = examsFile(env, 'triggers.json');
    await server.restart({
        whileStopped: async () => {
            fs.writeFileSync(legacy, JSON.stringify([
                { position: { world, x: a.x, y: a.y, z: a.z }, examName: 'smoke' },
                { position: { world, x: b.x, y: b.y, z: b.z }, examName: 'second' },
                { position: { world: 'not-a-uuid', x: 0, y: 0, z: 0 }, examName: 'smoke' },
                { examName: 'smoke' },
            ]));
        },
    });
    await loggedNow(server, 'Skipped entry 3 of triggers.json: it is not a block position and exam name');
    await loggedNow(server, 'Skipped entry 4 of triggers.json: it is not a block position and exam name');
    await loggedNow(server, 'Imported 2 exam blocks from 1.x');
    expect(fs.existsSync(legacy)).toBe(false);
    expect(fs.existsSync(`${legacy}.imported`)).toBe(true);
    await player.rejoin();
    await player.deOp();
    expect((await open(player, a)).title).toBe('Smoke Test - Question 1 / 2');
    player.chat('/exams cancel');
    expect((await open(player, b)).title).toBe('Second Exam - Question 1 / 1');
    fs.rmSync(`${legacy}.imported`, { force: true });
});

test("1.x's older signs.json is imported the same way when there is no triggers.json", RESTART, async ({ player, server, env }) => {
    const world = (await probe(server, 'world')).split(' ')[1];
    const at = lot();
    await player.makeOp();
    await placeStone(player, at);
    const signs = examsFile(env, 'signs.json');
    await server.restart({
        whileStopped: async () => fs.writeFileSync(signs, JSON.stringify([
            { position: { world, x: at.x, y: at.y, z: at.z }, examName: 'second' },
        ])),
    });
    await loggedNow(server, 'Imported 1 exam blocks from 1.x');
    expect(fs.existsSync(`${signs}.imported`)).toBe(true);
    await player.rejoin();
    await player.deOp();
    expect((await open(player, at)).title).toBe('Second Exam - Question 1 / 1');
    fs.rmSync(`${signs}.imported`, { force: true });
});

test('a triggers.json that is not JSON stops Exams starting, and is left for the operator to fix', RESTART, async ({ player, server, env }) => {
    const legacy = examsFile(env, 'triggers.json');
    try {
        await server.restart({ whileStopped: async () => fs.writeFileSync(legacy, '{ not json') });
        await loggedNow(server, /triggers\.json is not valid JSON, so its exam blocks were not imported/);
        expect(await probe(server, 'plugin Exams')).toBe('plugin Exams disabled');
        expect(fs.existsSync(legacy)).toBe(true);
    } finally {
        await server.restart({ whileStopped: async () => fs.rmSync(legacy, { force: true }) });
    }
    expect(await probe(server, 'plugin Exams')).toBe('plugin Exams enabled');
    void player;
});

test('Exams starts cleanly after a restart and makes new exam blocks', RESTART, async ({ player, server }) => {
    await server.restart();
    await player.rejoin();
    const at = lot();
    await player.makeOp();
    await placeStone(player, at);
    player.chat('/exams create smoke');
    await expect(player).toHaveReceivedMessage(message('block.created', { exam: 'Smoke Test' }));
});
