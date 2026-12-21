import { expect } from '@plugwright/runner';
import { ENVIRONMENTS, testIn } from '../support/envs.js';
import type { PlayerWrapper, ServerWrapper } from '@plugwright/runner';
import fs from 'node:fs';
import { historyRow, message } from '../support/text.js';
import { answerAndFollow, answerLast, click, examBlock, open, type Position } from '../support/exams.js';
import { probe } from '../support/console.js';
import { examsFile } from '../support/files.js';
import { linesNow, loggedNow } from '../support/log.js';
import { percentile, report, sampleTicks, worst, type TickSample } from '../support/stress.js';
import { setBalance, balanceBecomes } from '../support/money.js';
import { placeStone, rightClick, sleep } from '../support/world.js';
import { forgetDialogs, nextDialog } from '../lib/dialogs.js';

const test = testIn([ENVIRONMENTS.vault]);

/** How many bots take exams at once. A server rarely has this many at one exam block. */
const CROWD = 40;
/** A tick takes 50 ms at 20 TPS: an average above it is a server falling behind. */
const TICK_MS = 50;
/**
 * The slowest single tick allowed. A dev machine has the odd slow tick of its own (a collection, a
 * chunk made for a teleport), so this is not 50. What it catches is Exams blocking the main thread
 * on IO: a database wait is 3 seconds of SQLite's busy timeout, a network call hundreds of ms.
 */
const STALL_MS = 250;

const FULL = { requires: { consoleOutput: 'full' as const } };

/** One exam block every bot of a concurrent test uses, made once by whichever bot gets there first. */
const shared = new Map<string, Promise<Position>>();
function sharedBlock(player: PlayerWrapper, examId: string, name: string): Promise<Position> {
    let block = shared.get(examId);
    if (!block) {
        block = examBlock(player, examId, name);
        shared.set(examId, block);
    }
    return block;
}

/**
 * Holds each concurrent instance until all {@code CROWD} have joined, then lets them go together.
 * Forty logins on a fresh server cost the server ticks of their own; the measuring starts after
 * them, so what it sees is Exams, and the crowd reaches the exam block at the same moment.
 */
const GATE_TIMEOUT_MS = 60_000;
const gates = new Map<string, { arrived: number; open: Promise<void>; release: () => void }>();
async function allJoined(name: string, before: () => Promise<void>): Promise<void> {
    let gate = gates.get(name);
    if (!gate) {
        let release!: () => void;
        const open = new Promise<void>(resolve => { release = resolve; });
        gate = { arrived: 0, open, release };
        gates.set(name, gate);
    }
    gate.arrived += 1;
    if (gate.arrived === CROWD) {
        // The last to arrive starts the measuring, then lets everyone go.
        await before();
        gate.release();
    }
    // A bot that never arrives (kicked, say) must not hold the rest until the test times out: they
    // go on without it, and the counts the summary tests check then come up short.
    let timer: NodeJS.Timeout | undefined;
    const timedOut = new Promise<never>((_, reject) => {
        timer = setTimeout(() => reject(new Error(`only ${gate.arrived} of ${CROWD} players reached the ${name} gate`)),
            GATE_TIMEOUT_MS);
    });
    try {
        await Promise.race([gate.open, timedOut]);
    } finally {
        clearTimeout(timer);
    }
}

async function papi(server: ServerWrapper, name: string, text: string): Promise<string> {
    return (await server.execute(`papi parse ${name} ${text}`)).replace(/§./g, '').trim();
}

test('one player takes the exam first, so the crowd meets a warmed-up server', FULL, async ({ player }) => {
    const at = await sharedBlock(player, 'smoke', 'Smoke Test');
    await answerLast(player, await answerAndFollow(player, await open(player, at), 'Right'), 'Right');
    await expect(player).toHaveReceivedMessage(message('result.passed', { exam: 'Smoke Test' }));
});

const crowdLatencies: number[] = [];
let crowdTicks: { stop: () => Promise<TickSample[]> } | undefined;
let crowdLogStart = -1;

test(`${CROWD} players take one exam at one block at the same time`, { ...FULL, concurrency: CROWD, timeout: 180_000 },
    async ({ player, server }) => {
        const at = await sharedBlock(player, 'smoke', 'Smoke Test');
        await allJoined('crowd', async () => {
            crowdTicks = await sampleTicks(server);
            crowdLogStart = server.session.consoleLog.length;
        });
        const began = Date.now();
        const first = await open(player, at);
        crowdLatencies.push(Date.now() - began);
        await answerLast(player, await answerAndFollow(player, first, 'Right'), 'Right');
        await expect(player).toHaveReceivedMessage(message('result.passed', { exam: 'Smoke Test' }), { timeout: 15_000 });
    });

test('the crowd: every attempt concluded once, and the server kept up', FULL, async ({ server }) => {
    const ticks = worst(await crowdTicks!.stop());
    const concluded = server.session.consoleLog.slice(crowdLogStart).filter(line => /PROBE event conclude pw_\w+ smoke PASSED/.test(line));
    report('crowd', {
        bots: CROWD, concluded: concluded.length,
        openDialogMs: { p50: percentile(crowdLatencies, 50), p95: percentile(crowdLatencies, 95), max: Math.max(...crowdLatencies) },
        ...ticks,
    });
    // One state for every concurrent instance: each pushed its own latency.
    expect(crowdLatencies).toHaveLength(CROWD);
    expect(concluded).toHaveLength(CROWD);
    expect(percentile(crowdLatencies, 95)).toBeLessThan(2000);
    expect(ticks.maxAverageMs).toBeLessThan(TICK_MS);
    expect(ticks.maxTickMs).toBeLessThan(STALL_MS);
});

const paidLatencies: number[] = [];
let paidTicks: { stop: () => Promise<TickSample[]> } | undefined;

test(`${CROWD} players pay for one exam at once: Vault runs on the main thread`, { ...FULL, concurrency: CROWD, timeout: 180_000 },
    async ({ player, server }) => {
        await setBalance(server, player.username!, 150);
        const at = await sharedBlock(player, 'paid', 'Paid Exam');
        await allJoined('paid', async () => { paidTicks = await sampleTicks(server); });
        const began = Date.now();
        const dialog = await open(player, at);
        paidLatencies.push(Date.now() - began);
        await expect(player).toHaveReceivedMessage(message('start.paid', { exam: 'Paid Exam', amount: '100.00' }));
        await answerLast(player, dialog, 'Right');
        await expect(player).toHaveReceivedMessage(message('result.passed', { exam: 'Paid Exam' }), { timeout: 15_000 });
        await balanceBecomes(server, player.username!, 50);
    });

test('the paying crowd: each charged once, and the server kept up', FULL, async () => {
    const ticks = worst(await paidTicks!.stop());
    report('paying-crowd', {
        bots: CROWD, openDialogMs: { p50: percentile(paidLatencies, 50), p95: percentile(paidLatencies, 95) }, ...ticks,
    });
    expect(paidLatencies).toHaveLength(CROWD);
    expect(ticks.maxAverageMs).toBeLessThan(TICK_MS);
    expect(ticks.maxTickMs).toBeLessThan(STALL_MS);
});

const ROUNDS = 5;
let throughputTicks: { stop: () => Promise<TickSample[]> } | undefined;
let throughputStarted = 0;
let throughputLogStart = -1;
let throughputSamples: TickSample[] = [];
let throughputEnded = 0;

test(`${CROWD} players take ${ROUNDS} exams each back to back, and every attempt reaches the database`,
    { ...FULL, concurrency: CROWD, timeout: 300_000 }, async ({ player, server }) => {
        const at = await sharedBlock(player, 'anything-goes', 'Anything Goes');
        await allJoined('throughput', async () => {
            throughputTicks = await sampleTicks(server);
            throughputStarted = Date.now();
            throughputLogStart = server.session.consoleLog.length;
        });
        for (let i = 0; i < ROUNDS; i++) {
            await answerLast(player, await open(player, at), 'Right');
            await expect(player).toHaveReceivedMessage(message('result.passed', { exam: 'Anything Goes' }), { timeout: 15_000 });
            player.clearMessages();
        }
        // The measuring ends with the last round: the rejoins below check the database, not load.
        await allJoined('throughput-done', async () => {
            throughputEnded = Date.now();
            throughputSamples = await throughputTicks!.stop();
        });
        // On a new join the record is read from the database, not memory.
        await sleep(2000);
        await player.rejoin();
        await sleep(2000);
        expect(await papi(server, player.username!, '[%exams_attempts_anything-goes%]')).toBe(`[${ROUNDS}]`);
    });

test('the throughput run: attempts per second, and the server kept up', FULL, async ({ server }) => {
    const ticks = worst(throughputSamples);
    const seconds = (throughputEnded - throughputStarted) / 1000;
    report('throughput', { attempts: CROWD * ROUNDS, seconds, perSecond: (CROWD * ROUNDS) / seconds, ...ticks });
    // From this run's start only: the database spec makes this warning on purpose on the same server.
    const unsaved = server.session.consoleLog.slice(throughputLogStart).filter(line => /Could not save an attempt/.test(line));
    expect(unsaved).toHaveLength(0);
    expect(ticks.maxAverageMs).toBeLessThan(TICK_MS);
    expect(ticks.maxTickMs).toBeLessThan(STALL_MS);
});

test('a storm of clicks from one player opens one exam, and costs the server nothing', FULL, async ({ player, server }) => {
    const at = await examBlock(player, 'second', 'Second Exam');
    forgetDialogs(player.bot);
    await click(player, at);
    const ticks = await sampleTicks(server, 250);
    for (let i = 0; i < 200; i++) {
        void rightClick(player, at).catch(() => undefined);
        await sleep(10);
    }
    await sleep(1500);
    const samples = worst(await ticks.stop());
    expect(linesNow(server, new RegExp(`PROBE event commence ${player.username} `))).toHaveLength(1);
    report('click-storm', { clicks: 200, ...samples });
    expect(samples.maxTickMs).toBeLessThan(STALL_MS);
    void nextDialog;
});

test('a player with 10,000 attempts among 200,000 joins, takes exams and reads history quickly',
    { ...FULL, timeout: 240_000 }, async ({ server, createPlayer }) => {
        const name = 'pw_heavy';
        await probe(server, 'seed all smoke 200000');
        await loggedNow(server, /PROBE seed all smoke 200000 done in \d+ ms/, 120_000);
        await probe(server, `seed ${name} quarters 10000`);
        await loggedNow(server, new RegExp(`PROBE seed ${name} quarters 10000 done in \\d+ ms`), 60_000);
        const ticks = await sampleTicks(server, 250);
        const joined = Date.now();
        const heavy = await createPlayer({ username: name });
        // Loaded once the placeholder reads the count.
        let loadedMs = -1;
        while (Date.now() - joined < 30_000) {
            if (await papi(server, name, '[%exams_attempts_quarters%]') === '[10000]') {
                loadedMs = Date.now() - joined;
                break;
            }
            await sleep(100);
        }
        expect(loadedMs).toBeGreaterThan(-1);
        expect(await papi(server, name, '[%exams_best_quarters%|%exams_passed_quarters%]')).toBe('[100|true]');
        const asked = Date.now();
        heavy.chat('/exams history');
        await expect(heavy).toHaveReceivedMessage(message('history.header', { player: name }));
        await expect(heavy).toHaveReceivedMessage(historyRow('Quarters', /passed|failed/, /100|50/));
        const historyMs = Date.now() - asked;
        const at = await examBlock(heavy, 'quarters', 'Quarters');
        const began = Date.now();
        await open(heavy, at);
        const openMs = Date.now() - began;
        const samples = worst(await ticks.stop());
        report('large-history', {
            rows: 210000, playerRows: 10000, recordsLoadedMs: loadedMs, historyMs, openDialogMs: openMs, ...samples,
        });
        expect(loadedMs).toBeLessThan(2000);
        expect(historyMs).toBeLessThan(2000);
        expect(samples.maxTickMs).toBeLessThan(STALL_MS);
    });

test('5,000 exam blocks from 1.x import at start, and a click finds one among them at once',
    { requires: { consoleOutput: 'full' as const, restart: true }, timeout: 300_000 }, async ({ player, server, env }) => {
        const world = (await probe(server, 'world')).split(' ')[1];
        const legacy = examsFile(env, 'triggers.json');
        const entries = Array.from({ length: 5000 }, (_, i) => ({
            position: { world, x: 20_000 + (i % 100) * 2, y: -60, z: 20_000 + Math.floor(i / 100) * 2 },
            examName: i % 2 === 0 ? 'smoke' : 'second',
        }));
        const stopped = Date.now();
        await server.restart({ whileStopped: async () => fs.writeFileSync(legacy, JSON.stringify(entries)) });
        const restartMs = Date.now() - stopped;
        await loggedNow(server, 'Imported 5000 exam blocks from 1.x');
        fs.rmSync(`${legacy}.imported`, { force: true });
        await player.rejoin();
        await player.makeOp();
        const target = entries[4999].position;
        await placeStone(player, target);
        await player.deOp();
        const began = Date.now();
        const dialog = await open(player, target);
        const openMs = Date.now() - began;
        expect(dialog.title).toBe('Second Exam - Question 1 / 1');
        report('legacy-import', { blocks: 5000, restartMs, openDialogMs: openMs });
    });

// ---- What 40 logins cost, with Exams on and then off ----
// The limits above are measured from after each crowd has joined. These cases measure the joins
// themselves on the same warmed-up server, first with Exams running and then with it disabled, so
// login cost and Exams' own work at a join can be told apart. Last in the file; a restart turns Exams back on.
async function crowdJoins(name: string): Promise<void> {
    await allJoined(name, async () => undefined);
    // Exams reads each player's records as they join: give that time to land in the measuring.
    await sleep(3000);
}

let joinTicks: { stop: () => Promise<TickSample[]> } | undefined;

// Unmeasured: without it the first measured batch pays for warming the login path, and the
// second, Exams off, would look cheaper for that alone.
test(`${CROWD} players join at once, to warm the login path`, { ...FULL, concurrency: CROWD, timeout: 120_000 },
    () => crowdJoins('joins-warm'));

test('before a crowd joins with Exams on, the tick measuring starts', FULL, async ({ server }) => {
    joinTicks = await sampleTicks(server, 250);
});

test(`${CROWD} players join at once with Exams on`, { ...FULL, concurrency: CROWD, timeout: 120_000 },
    () => crowdJoins('joins-on'));

let joinsWithExams: ReturnType<typeof worst> | undefined;

test('with Exams on the joins are measured, then Exams is disabled for the control', FULL, async ({ server }) => {
    joinsWithExams = worst(await joinTicks!.stop());
    report('joins-exams-on', { bots: CROWD, ...joinsWithExams });
    expect(await probe(server, 'disable Exams')).toBe('disable Exams disabled');
    joinTicks = await sampleTicks(server, 250);
});

test(`${CROWD} players join at once with Exams off`, { ...FULL, concurrency: CROWD, timeout: 120_000 },
    () => crowdJoins('joins-off'));

test('the joins: Exams adds no stall of its own to a crowd logging in', { requires: { consoleOutput: 'full', restart: true } },
    async ({ server }) => {
    const without = worst(await joinTicks!.stop());
    report('joins-exams-off', { bots: CROWD, ...without });
    // Exams back on for the specs that run after this file on the same server.
    await server.restart();
    await loggedNow(server, /Loaded \d+ exams/, 30_000);
    // A dev machine's slowest login tick varies run to run; what Exams must not add is a stall of
    // its own, a database or network wait on the main thread, on top of what logins cost anyway.
    expect(joinsWithExams!.maxTickMs).toBeLessThan(Math.max(STALL_MS, without.maxTickMs * 1.5));
});
