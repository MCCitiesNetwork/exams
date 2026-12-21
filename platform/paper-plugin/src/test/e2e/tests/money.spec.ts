import { expect } from '@plugwright/runner';
import { ENVIRONMENTS, testIn } from '../support/envs.js';
import { message } from '../support/text.js';
import { answerLast, click, examBlock, open } from '../support/exams.js';
import { balance, balanceBecomes, setBalance } from '../support/money.js';
import { loggedNow } from '../support/log.js';
import { sleep } from '../support/world.js';
import { forgetDialogs, nextDialog } from '../lib/dialogs.js';

const test = testIn([ENVIRONMENTS.vault]);

const FULL = { requires: { consoleOutput: 'full' as const } };

/**
 * Essentials pays a name only when it has an account for it: one a player of that name made by
 * joining. Vault has no way to make one, so the bank account is a player that joined once.
 */
async function openBank(createPlayer: (options?: { username?: string }) => Promise<{ bot: { quit(): void } }>): Promise<void> {
    const bank = await createPlayer({ username: 'e2e_bank' });
    await sleep(500);
    bank.bot.quit();
    await sleep(500);
}

test('a player who cannot pay the fee is told what it is and the exam does not start', async ({ player, server }) => {
    await setBalance(server, player.username!, 99.99);
    const at = await examBlock(player, 'paid', 'Paid Exam');
    forgetDialogs(player.bot);
    const shown = nextDialog(player.bot, 2000).then(() => true, () => false);
    await click(player, at);
    await expect(player).toHaveReceivedMessage(message('start.not-enough-money', { amount: '100.00' }));
    expect(await shown).toBe(false);
    expect(await balance(server, player.username!)).toBe(99.99);
});

test('exactly the fee is enough, and it is taken once', FULL, async ({ player, server }) => {
    await setBalance(server, player.username!, 100);
    const at = await examBlock(player, 'paid', 'Paid Exam');
    const dialog = await open(player, at);
    await expect(player).toHaveReceivedMessage(message('start.paid', { exam: 'Paid Exam', amount: '100.00' }));
    await balanceBecomes(server, player.username!, 0);
    // Clicking again while taking it shows the question; it does not charge again.
    await open(player, at);
    await sleep(500);
    expect(await balance(server, player.username!)).toBe(0);
    await answerLast(player, dialog, 'Right');
    await expect(player).toHaveReceivedMessage(message('result.passed', { exam: 'Paid Exam' }));
    await loggedNow(server, `PROBE event conclude ${player.username} paid PASSED`);
});

test('a fee rounded when the file was read is what is shown and what is charged', async ({ player, server }) => {
    await setBalance(server, player.username!, 20);
    const at = await examBlock(player, 'rounded', 'Rounded');
    await open(player, at);
    await expect(player).toHaveReceivedMessage(message('start.paid', { exam: 'Rounded', amount: '12.35' }));
    await balanceBecomes(server, player.username!, 7.65);
});

test('a fee that rounds to nothing is free: no charge, no paid message', async ({ player, server }) => {
    await setBalance(server, player.username!, 0);
    const at = await examBlock(player, 'tiny', 'Tiny Fee');
    const dialog = await open(player, at);
    expect(dialog.title).toBe('Tiny Fee - Question 1 / 1');
    await expect(player).not.toHaveReceivedMessage('You paid', { timeout: 500 });
});

test('a fee with thousands separators reads that way', async ({ player, server }) => {
    await setBalance(server, player.username!, 1000);
    const at = await examBlock(player, 'expensive', 'Expensive');
    await click(player, at);
    await expect(player).toHaveReceivedMessage(message('start.not-enough-money', { amount: '1,234,567.89' }));
});

test('a fee paid to a named account reaches it, and a refund on cancel takes it back', FULL, async ({ player, server, createPlayer }) => {
    await openBank(createPlayer);
    await setBalance(server, player.username!, 30);
    const bankBefore = await balance(server, 'e2e_bank').catch(() => 0);
    const at = await examBlock(player, 'refundable', 'Refundable');
    await click(player, at);
    await expect(player).toHaveReceivedMessage(message('start.paid', { exam: 'Refundable', amount: '25.50' }));
    await balanceBecomes(server, player.username!, 4.5);
    await balanceBecomes(server, 'e2e_bank', bankBefore + 25.5);
    await sleep(300);
    player.chat('/exams cancel');
    await expect(player).toHaveReceivedMessage(message('cancel.cancelled'));
    await expect(player).toHaveReceivedMessage(message('cancel.refunded', { amount: '25.50' }));
    await balanceBecomes(server, player.username!, 30);
    await balanceBecomes(server, 'e2e_bank', bankBefore);
});

test("1.x's administrator key names the account, and a fee not refunded on cancel says so", async ({ player, server, createPlayer }) => {
    await openBank(createPlayer);
    await setBalance(server, player.username!, 10);
    const bankBefore = await balance(server, 'e2e_bank').catch(() => 0);
    const at = await examBlock(player, 'kept-fee', 'Kept Fee');
    await click(player, at);
    await expect(player).toHaveReceivedMessage(message('start.paid', { exam: 'Kept Fee', amount: '10.00' }));
    await balanceBecomes(server, 'e2e_bank', bankBefore + 10);
    await sleep(300);
    player.chat('/exams cancel');
    await expect(player).toHaveReceivedMessage(message('cancel.not-refunded'));
    await sleep(500);
    expect(await balance(server, player.username!)).toBe(0);
});

test('a time-out keeps the fee, even on an exam refunded on cancel', FULL, async ({ player, server }) => {
    await setBalance(server, player.username!, 5);
    const at = await examBlock(player, 'paid-timed', 'Paid Timed');
    await click(player, at);
    await expect(player).toHaveReceivedMessage(message('start.paid', { exam: 'Paid Timed', amount: '5.00' }));
    await expect(player).toHaveReceivedMessage(message('result.timed-out', { exam: 'Paid Timed' }), { timeout: 6000 });
    await loggedNow(server, `PROBE event conclude ${player.username} paid-timed TIMED_OUT`);
    await sleep(500);
    expect(await balance(server, player.username!)).toBe(0);
    await expect(player).not.toHaveReceivedMessage('refunded', { timeout: 200 });
});

test('a paid exam stopped by another plugin gives the fee back', FULL, async ({ player, server }) => {
    await setBalance(server, player.username!, 100);
    const at = await examBlock(player, 'paid', 'Paid Exam');
    await server.execute('examsprobe cancel commence on');
    try {
        await click(player, at);
        await expect(player).toHaveReceivedMessage(message('start.cancelled-by-plugin'));
        await balanceBecomes(server, player.username!, 100);
    } finally {
        await server.execute('examsprobe cancel commence off');
    }
});

test('leaving a paid exam abandons it and keeps the fee', FULL, async ({ player, server }) => {
    await setBalance(server, player.username!, 100);
    const at = await examBlock(player, 'paid', 'Paid Exam');
    await open(player, at);
    await balanceBecomes(server, player.username!, 0);
    await player.rejoin();
    await loggedNow(server, `PROBE event conclude ${player.username} paid ABANDONED`);
    await sleep(500);
    expect(await balance(server, player.username!)).toBe(0);
});

test('requirements and prerequisites are checked before any fee is taken', async ({ player, server }) => {
    await setBalance(server, player.username!, 100);
    const at = await examBlock(player, 'paid-gated', 'Paid Gated');
    await click(player, at);
    await expect(player).toHaveReceivedMessage(message('requirement.not-met'));
    await sleep(500);
    expect(await balance(server, player.username!)).toBe(100);
});

test('a fee for an account the economy does not have is not taken, and the operator is told why', FULL, async ({ player, server }) => {
    await setBalance(server, player.username!, 5);
    const at = await examBlock(player, 'ghost-account', 'Ghost Account');
    forgetDialogs(player.bot);
    const shown = nextDialog(player.bot, 2000).then(() => true, () => false);
    await click(player, at);
    await expect(player).toHaveReceivedMessage(message('start.payment-failed'));
    expect(await shown).toBe(false);
    await loggedNow(server, /Could not charge [0-9a-f-]{36} the 5\.0 fee for ghost-account through Vault \(EssentialsX Economy\): Vault refused the deposit to e2e_ghost_bank/);
    // The withdrawal was put back.
    await balanceBecomes(server, player.username!, 5);
});

test('a refund the account can no longer pay is reported to the player and logged for staff', FULL, async ({ player, server, createPlayer }) => {
    await openBank(createPlayer);
    await setBalance(server, player.username!, 30);
    const at = await examBlock(player, 'refundable', 'Refundable');
    await click(player, at);
    await expect(player).toHaveReceivedMessage(message('start.paid', { exam: 'Refundable', amount: '25.50' }));
    // The account spends what it was paid before the cancel.
    await setBalance(server, 'e2e_bank', 0);
    await sleep(300);
    player.chat('/exams cancel');
    await expect(player).toHaveReceivedMessage(message('cancel.cancelled'));
    await expect(player).toHaveReceivedMessage(message('cancel.refund-failed'));
    await loggedNow(server, /Could not refund 25\.5 from e2e_bank to [0-9a-f-]{36} for refundable: Vault refused the withdrawal from e2e_bank/);
    // The player is not paid twice, nor the account charged below nothing.
    await balanceBecomes(server, player.username!, 4.5);
});
