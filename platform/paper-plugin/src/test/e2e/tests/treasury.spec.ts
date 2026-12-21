import { expect } from '@plugwright/runner';
import type { ServerWrapper } from '@plugwright/runner';
import { ENVIRONMENTS, testIn } from '../support/envs.js';
import { message } from '../support/text.js';
import { answerLast, click, examBlock, open } from '../support/exams.js';
import { probe } from '../support/console.js';
import { logged, loggedNow } from '../support/log.js';
import { sleep } from '../support/world.js';
import { LOADED_EXAMS } from '../support/fixtures.js';

/** Fees through Treasury, beside a Vault economy it replaces. Needs -PtreasuryRelease and Docker. */
const test = testIn([ENVIRONMENTS.treasury]);
const FULL = { requires: { consoleOutput: 'full' as const } };
/** What Treasury gives a new player. */
const STARTING = 10000;

/**
 * A Treasury balance, read through its API by the probe. Treasury answers /bal after the command
 * returns, so RCON gets nothing back; the probe logs the balance once Treasury has read it.
 */
async function treasuryBalance(server: ServerWrapper, holder: string): Promise<number> {
    const from = server.session.consoleLog.length;
    await probe(server, `balance ${holder}`);
    const answer = new RegExp(`PROBE balance ${holder.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')} (= (\\S+)|failed .*)$`);
    const deadline = Date.now() + 5000;
    while (Date.now() < deadline) {
        for (const line of server.session.consoleLog.slice(from)) {
            const match = answer.exec(line);
            if (!match) continue;
            if (!match[2] || match[2] === 'null') throw new Error(`no Treasury balance for ${holder}: ${line}`);
            return Number(match[2]);
        }
        await sleep(50);
    }
    throw new Error(`the probe did not log a balance for ${holder}`);
}

async function balance(server: ServerWrapper, name: string): Promise<number> {
    return treasuryBalance(server, name);
}

async function government(server: ServerWrapper, account: string): Promise<number> {
    return treasuryBalance(server, `gov:${account}`);
}

async function becomes(read: () => Promise<number>, expected: number, what: string): Promise<void> {
    const deadline = Date.now() + 8000;
    let seen = NaN;
    while (Date.now() < deadline) {
        seen = await read().catch(() => NaN);
        if (Math.abs(seen - expected) < 0.001) return;
        await sleep(250);
    }
    throw new Error(`${what} is ${seen}, not ${expected}`);
}

test('Treasury takes the fees when it is installed beside a Vault economy', FULL, async ({ server }) => {
    await logged(server, 'Exam fees go through Treasury');
    await logged(server, /Created the Treasury account 'Exams' \(#\d+\) for exam fees|Loaded \d+ exams/);
    await logged(server, `Loaded ${LOADED_EXAMS} exams`);
});

test('a fee is taken from the player\'s Treasury account', FULL, async ({ player, server }) => {
    const at = await examBlock(player, 'paid', 'Paid Exam');
    const dialog = await open(player, at);
    await expect(player).toHaveReceivedMessage(message('start.paid', { exam: 'Paid Exam', amount: '100.00' }));
    await becomes(() => balance(server, player.username!), STARTING - 100, 'the balance');
    await answerLast(player, dialog, 'Right');
    await expect(player).toHaveReceivedMessage(message('result.passed', { exam: 'Paid Exam' }));
});

test('a fee more than the player has is refused before anything moves', async ({ player, server }) => {
    const at = await examBlock(player, 'expensive', 'Expensive');
    await click(player, at);
    await expect(player).toHaveReceivedMessage(message('start.not-enough-money', { amount: '1,234,567.89' }));
    expect(await balance(server, player.username!)).toBe(STARTING);
});

test('a fee for an account Treasury does not know goes to Exams\' own account, warned about once', FULL, async ({ player, server }) => {
    const at = await examBlock(player, 'ghost-account', 'Ghost Account');
    await open(player, at);
    await expect(player).toHaveReceivedMessage(message('start.paid', { exam: 'Ghost Account', amount: '5.00' }));
    await loggedNow(server, "Treasury has no government account or player called 'e2e_ghost_bank', so its exam fees go to Exams' own account.");
    player.chat('/exams cancel');
    await expect(player).toHaveReceivedMessage(message('cancel.not-refunded'));
    await becomes(() => balance(server, player.username!), STARTING - 5, 'the balance');
});

test('a fee for a government account reaches it, and a refund on cancel takes it back', FULL, async ({ player, server }) => {
    await server.execute('government account create e2e_bank');
    await sleep(500);
    const before = await government(server, 'e2e_bank');
    const at = await examBlock(player, 'refundable', 'Refundable');
    await click(player, at);
    await expect(player).toHaveReceivedMessage(message('start.paid', { exam: 'Refundable', amount: '25.50' }));
    await becomes(() => government(server, 'e2e_bank'), before + 25.5, 'e2e_bank');
    await sleep(300);
    player.chat('/exams cancel');
    await expect(player).toHaveReceivedMessage(message('cancel.refunded', { amount: '25.50' }));
    await becomes(() => government(server, 'e2e_bank'), before, 'e2e_bank');
    await becomes(() => balance(server, player.username!), STARTING, 'the balance');
});

test('a refund the account can no longer pay is reported to the player and logged for staff', FULL, async ({ player, server }) => {
    await server.execute('government account create e2e_bank');
    const at = await examBlock(player, 'refundable', 'Refundable');
    await click(player, at);
    await expect(player).toHaveReceivedMessage(message('start.paid', { exam: 'Refundable', amount: '25.50' }));
    // The department spends everything it has before the cancel.
    const held = await government(server, 'e2e_bank');
    await server.execute(`government payout e2e_bank ${player.username} ${held.toFixed(2)}`);
    await becomes(() => government(server, 'e2e_bank'), 0, 'e2e_bank');
    player.chat('/exams cancel');
    await expect(player).toHaveReceivedMessage(message('cancel.refund-failed'));
    await loggedNow(server, /Could not refund 25\.5 from e2e_bank to [0-9a-f-]{36} for refundable/);
});

test('a second click while the fee is still being taken says so, and charges once', FULL, async ({ player, server }) => {
    const at = await examBlock(player, 'paid', 'Paid Exam');
    // Payments queue behind database work on Exams' one IO thread: hold that thread up.
    await probe(server, 'lockdb 6');
    await loggedNow(server, 'PROBE lockdb held');
    player.chat('/exams history');
    await sleep(200);
    await click(player, at);
    await click(player, at);
    await expect(player).toHaveReceivedMessage(message('start.payment-pending'), { timeout: 4000 });
    await expect(player).toHaveReceivedMessage(message('start.paid', { exam: 'Paid Exam', amount: '100.00' }), { timeout: 15_000 });
    await loggedNow(server, 'PROBE lockdb released', 15_000);
    await becomes(() => balance(server, player.username!), STARTING - 100, 'the balance');
});

test('a player who leaves while paying gets the fee back, and no exam starts', FULL, async ({ player, server, createPlayer }) => {
    const at = await examBlock(player, 'paid', 'Paid Exam');
    const name = player.username!;
    await probe(server, 'lockdb 6');
    await loggedNow(server, 'PROBE lockdb held');
    player.chat('/exams history');
    await sleep(200);
    await click(player, at);
    player.bot.quit();
    await loggedNow(server, 'PROBE lockdb released', 15_000);
    await sleep(3000);
    await becomes(() => balance(server, name), STARTING, 'the balance');
    const back = await createPlayer({ username: name });
    back.chat('/exams show');
    await expect(back).toHaveReceivedMessage(message('answer.not-taking-exam'));
});
