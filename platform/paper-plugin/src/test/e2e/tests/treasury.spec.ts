import { expect, poll, sleep } from '@plugwright/runner';
import type { ServerWrapper } from '@plugwright/runner';
import { probe, withHeldPayments } from '../support/console.js';
import { ENVIRONMENTS, testIn } from '../support/envs.js';
import { answerLast, click, examBlock, kickedAsItStarts, open } from '../support/exams.js';
import { examsFile, withReloaded } from '../support/files.js';
import { LOADED_EXAMS } from '../support/fixtures.js';
import { logged, loggedNow, notReceived } from '../support/log.js';
import { amountBecomes } from '../support/money.js';
import { restartWithPlayersOnline } from '../support/restart.js';
import { literal, message } from '../support/text.js';

/** Fees through Treasury, beside a Vault economy it replaces. Needs -PtreasuryRelease and Docker. */
const test = testIn([ENVIRONMENTS.treasury]);
/** What Treasury gives a new player. */
const STARTING = 10000;

/**
 * A Treasury balance, read through its API by the probe. Treasury answers /bal after the command
 * returns, so RCON gets nothing back; the probe logs the balance once Treasury has read it.
 */
async function balance(server: ServerWrapper, holder: string): Promise<number> {
    const from = server.session.consoleLog.length;
    await probe(server, `balance ${holder}`);
    const answer = new RegExp(`PROBE balance ${literal(holder)} (= (\\S+)|failed .*)$`);
    const match = await poll(() => server.session.consoleLog.slice(from).map(line => answer.exec(line)).find(found => found) ?? undefined,
        { message: `the probe did not log a balance for ${holder}` });
    if (!match[2] || match[2] === 'null') throw new Error(`no Treasury balance for ${holder}: ${match[0]}`);
    return Number(match[2]);
}

function government(server: ServerWrapper, account: string): Promise<number> {
    return balance(server, `gov:${account}`);
}

test('Treasury takes the fees when it is installed beside a Vault economy', async ({ server }) => {
    await logged(server, 'Exam fees go through Treasury');
    await logged(server, /Created the Treasury account 'Exams' \(#\d+\) for exam fees/);
    await logged(server, `Loaded ${LOADED_EXAMS} exams`);
});

test('a fee is taken from the player\'s Treasury account', async ({ player, server }) => {
    const at = await examBlock(player, 'paid', 'Paid Exam');
    const dialog = await open(player, at);
    await expect(player).toHaveReceivedMessage(message('start.paid', { exam: 'Paid Exam', amount: '100.00' }));
    await amountBecomes(() => balance(server, player.username!), STARTING - 100, 'the balance');
    await answerLast(player, dialog, 'Right');
    await expect(player).toHaveReceivedMessage(message('result.passed', { exam: 'Paid Exam' }));
});

test('a fee more than the player has is refused before anything moves', async ({ player, server }) => {
    const at = await examBlock(player, 'expensive', 'Expensive');
    await click(player, at);
    await expect(player).toHaveReceivedMessage(message('start.not-enough-money', { amount: '1,234,567.89' }));
    expect(await balance(server, player.username!)).toBe(STARTING);
});

test('a fee for an account Treasury does not know goes to Exams\' own account, warned about once', async ({ player, server }) => {
    const at = await examBlock(player, 'ghost-account', 'Ghost Account');
    await open(player, at);
    await expect(player).toHaveReceivedMessage(message('start.paid', { exam: 'Ghost Account', amount: '5.00' }));
    await loggedNow(server, "Treasury has no government account or player called 'e2e_ghost_bank', so its exam fees go to Exams' own account.");
    player.chat('/exams cancel');
    await expect(player).toHaveReceivedMessage(message('cancel.not-refunded'));
    await amountBecomes(() => balance(server, player.username!), STARTING - 5, 'the balance');
});

test('a fee for a government account reaches it, and a refund on cancel takes it back', async ({ player, server }) => {
    await server.execute('government account create e2e_bank');
    await sleep(500);
    const before = await government(server, 'e2e_bank');
    const at = await examBlock(player, 'refundable', 'Refundable');
    await click(player, at);
    await expect(player).toHaveReceivedMessage(message('start.paid', { exam: 'Refundable', amount: '25.50' }));
    await amountBecomes(() => government(server, 'e2e_bank'), before + 25.5, 'e2e_bank');
    await sleep(300);
    player.chat('/exams cancel');
    await expect(player).toHaveReceivedMessage(message('cancel.refunded', { amount: '25.50' }));
    await amountBecomes(() => government(server, 'e2e_bank'), before, 'e2e_bank');
    await amountBecomes(() => balance(server, player.username!), STARTING, 'the balance');
});

test('a refund the account can no longer pay is reported to the player and logged for staff', async ({ player, server }) => {
    await server.execute('government account create e2e_bank');
    const at = await examBlock(player, 'refundable', 'Refundable');
    await click(player, at);
    await expect(player).toHaveReceivedMessage(message('start.paid', { exam: 'Refundable', amount: '25.50' }));
    // The department spends everything it has before the cancel.
    const held = await government(server, 'e2e_bank');
    await server.execute(`government payout e2e_bank ${player.username} ${held.toFixed(2)}`);
    await amountBecomes(() => government(server, 'e2e_bank'), 0, 'e2e_bank');
    player.chat('/exams cancel');
    await expect(player).toHaveReceivedMessage(message('cancel.refund-failed'));
    await loggedNow(server, /Could not refund 25\.5 from #\d+ to [0-9a-f-]{36} for refundable/);
});

test('a reload with another treasury-account sends fees there', async ({ player, server, env }) => {
    const at = await examBlock(player, 'paid', 'Paid Exam');
    const before = await balance(server, 'exams:Exams');
    await withReloaded(server, examsFile(env, 'config.yml'),
        original => original!.replace(/^treasury-account:.*$/m, 'treasury-account: "Education"'), async () => {
            await loggedNow(server, /Created the Treasury account 'Education' \(#\d+\) for exam fees/);
            await click(player, at);
            await expect(player).toHaveReceivedMessage(message('start.paid', { exam: 'Paid Exam', amount: '100.00' }));
            await amountBecomes(() => balance(server, 'exams:Education'), 100, 'Education');
            expect(await balance(server, 'exams:Exams')).toBe(before);
        });
});

/** The probe pays through Vault, as Exams 1.x did, so Treasury makes a SYSTEM account with the probe's name. */
test('an account Treasury made for a plugin that paid through Vault is used, not made again', async ({ player, server, env }) => {
    const at = await examBlock(player, 'paid', 'Paid Exam');
    await probe(server, `vaultpay ${player.username!}`);
    await loggedNow(server, `PROBE vaultpay ${player.username!} = SUCCESS`);
    await amountBecomes(() => balance(server, 'vault:ExamsProbe'), -1, 'ExamsProbe');
    const from = server.session.consoleLog.length;
    await withReloaded(server, examsFile(env, 'config.yml'),
        original => original!.replace(/^treasury-account:.*$/m, 'treasury-account: "ExamsProbe"'), async () => {
            await click(player, at);
            await expect(player).toHaveReceivedMessage(message('start.paid', { exam: 'Paid Exam', amount: '100.00' }));
            await amountBecomes(() => balance(server, 'vault:ExamsProbe'), 99, 'ExamsProbe');
        });
    expect(server.session.consoleLog.slice(from).filter(line => line.includes('Created the Treasury account'))).toEqual([]);
});

test('a second click while the fee is still being taken says so, and charges once', async ({ player, server }) => {
    const at = await examBlock(player, 'paid', 'Paid Exam');
    await withHeldPayments(server, async () => {
        await click(player, at);
        await click(player, at);
        await expect(player).toHaveReceivedMessage(message('start.payment-pending'), { timeout: 4000 });
    });
    await expect(player).toHaveReceivedMessage(message('start.paid', { exam: 'Paid Exam', amount: '100.00' }), { timeout: 15_000 });
    await amountBecomes(() => balance(server, player.username!), STARTING - 100, 'the balance');
});

test('a player who leaves while paying gets the fee back, and no exam starts', async ({ player, server, createPlayer }) => {
    const at = await examBlock(player, 'paid', 'Paid Exam');
    const name = player.username!;
    await withHeldPayments(server, async () => {
        await click(player, at);
        player.bot.quit();
        // The server must see them gone before the payment is let through.
        await sleep(500);
    });
    // The balance reads the same before the fee is taken and after it is given back.
    await sleep(3000);
    await amountBecomes(() => balance(server, name), STARTING, 'the balance');
    const back = await createPlayer({ username: name });
    back.chat('/exams show');
    await expect(back).toHaveReceivedMessage(message('answer.not-taking-exam'));
});

test('a payment that hangs holds up no database work', async ({ player, server, createPlayer }) => {
    const at = await examBlock(player, 'paid', 'Paid Exam');
    const free = await examBlock(player, 'smoke', 'Smoke Test');
    // Before the hold: Treasury may need the balances to make a new player's account.
    const other = await createPlayer();
    await withHeldPayments(server, async () => {
        await click(player, at);
        await open(other, free);
        other.chat('/exams history');
        await expect(other).toHaveReceivedMessage(message('history.empty', { player: other.username! }));
        await notReceived(player, message('start.paid', { exam: 'Paid Exam', amount: '100.00' }), 0);
    });
    await expect(player).toHaveReceivedMessage(message('start.paid', { exam: 'Paid Exam', amount: '100.00' }));
});

test('a player kicked as the exam starts, once the payment is back, leaves no exam open', async ({ player, server }) => {
    const at = await examBlock(player, 'paid', 'Paid Exam');
    await kickedAsItStarts(player, server, at, 'paid');
});

test('a fee paid while the server stops is refunded before it is down', { requires: { restart: true }, timeout: 180_000 },
    async ({ player, server }) => {
        const at = await examBlock(player, 'paid', 'Paid Exam');
        // Nothing can release this lock once the server stops, so it lets go by itself. Until then the
        // payment waits, and the stop finds it still to be made.
        await probe(server, 'lockpayments 3');
        await loggedNow(server, 'PROBE lockpayments held');
        await click(player, at);
        await restartWithPlayersOnline(server);
        await expect(player).toHaveReceivedMessage(message('cancel.refunded', { amount: '100.00' }));
        await notReceived(player, message('start.paid', { exam: 'Paid Exam', amount: '100.00' }), 0);
        await player.rejoin();
        await amountBecomes(() => balance(server, player.username!), STARTING, 'the balance');
        player.chat('/exams show');
        await expect(player).toHaveReceivedMessage(message('answer.not-taking-exam'));
    });
