import { expect } from '@plugwright/runner';
import { ENVIRONMENTS, testIn } from '../support/envs.js';
import { message } from '../support/text.js';
import { examBlock, open, click } from '../support/exams.js';
import { probe, serverBlock } from '../support/console.js';
import { loggedNow, notLoggedNow } from '../support/log.js';
import { dig, lot, placeStone, sleep } from '../support/world.js';
import { forgetDialogs, nextDialog } from '../lib/dialogs.js';

const test = testIn([ENVIRONMENTS.vault]);

const FULL = { requires: { consoleOutput: 'full' as const } };

test('creating an exam block tells other plugins who, which exam and where', FULL, async ({ player, server }) => {
    const at = await examBlock(player, 'smoke', 'Smoke Test');
    await loggedNow(server, `PROBE event create ${player.username} smoke at ${at.x},${at.y},${at.z}`);
});

test('a block that already starts an exam cannot start another', async ({ player }) => {
    const at = await examBlock(player, 'smoke', 'Smoke Test');
    await player.makeOp();
    player.chat('/exams create second');
    await expect(player).toHaveReceivedMessage(message('block.already-exists'));
    await player.deOp();
    // It still starts the first.
    const dialog = await open(player, at);
    expect(dialog.title).toBe('Smoke Test - Question 1 / 2');
});

test('another plugin can stop an exam block being made', FULL, async ({ player, server }) => {
    await probe(server, 'cancel create on');
    try {
        const at = lot();
        await player.makeOp();
        await placeStone(player, at);
        player.chat('/exams create smoke');
        await expect(player).toHaveReceivedMessage(message('block.blocked'));
        await player.deOp();
        forgetDialogs(player.bot);
        const shown = nextDialog(player.bot, 2000).then(() => true, () => false);
        await click(player, at);
        expect(await shown).toBe(false);
    } finally {
        await probe(server, 'cancel create off');
    }
});

test('/exams remove takes the block away and it starts nothing', FULL, async ({ player, server }) => {
    const at = await examBlock(player, 'smoke', 'Smoke Test');
    await player.makeOp();
    player.chat('/exams remove');
    await expect(player).toHaveReceivedMessage(message('block.removed'));
    expect(await serverBlock(server, at)).toBe('AIR');
    await loggedNow(server, `PROBE event remove ${player.username} smoke at ${at.x},${at.y},${at.z}`);
    player.chat(`/setblock ${at.x} ${at.y} ${at.z} minecraft:stone`);
    await sleep(300);
    player.chat('/exams remove');
    await expect(player).toHaveReceivedMessage(message('block.not-an-exam-block'));
});

test('another plugin can stop an exam block being removed, by command or by breaking', FULL, async ({ player, server }) => {
    const at = await examBlock(player, 'smoke', 'Smoke Test');
    await probe(server, 'cancel remove on');
    try {
        await player.makeOp();
        player.chat('/exams remove');
        await expect(player).toHaveReceivedMessage(message('block.blocked'));
        expect(await serverBlock(server, at)).toBe('STONE');
        await server.execute(`gamemode creative ${player.username}`);
        await sleep(300);
        await dig(player, at);
        await sleep(500);
        expect(await serverBlock(server, at)).toBe('STONE');
    } finally {
        await probe(server, 'cancel remove off');
    }
    await player.deOp();
    const dialog = await open(player, at);
    expect(dialog.title).toBe('Smoke Test - Question 1 / 2');
});

test('an operator breaking an exam block removes it', FULL, async ({ player, server }) => {
    const at = await examBlock(player, 'smoke', 'Smoke Test');
    await player.makeOp();
    await server.execute(`gamemode creative ${player.username}`);
    await sleep(300);
    await dig(player, at);
    await loggedNow(server, `PROBE event remove ${player.username} smoke at ${at.x},${at.y},${at.z}`);
    player.chat(`/setblock ${at.x} ${at.y} ${at.z} minecraft:stone`);
    await sleep(300);
    player.chat('/exams remove');
    await expect(player).toHaveReceivedMessage(message('block.not-an-exam-block'));
});

test('a player cannot break an exam block', FULL, async ({ player, server }) => {
    const at = await examBlock(player, 'smoke', 'Smoke Test');
    // Creative breaks at once, so the break is decided by Exams alone.
    await server.execute(`gamemode creative ${player.username}`);
    await sleep(300);
    await dig(player, at);
    await sleep(800);
    expect(await serverBlock(server, at)).toBe('STONE');
    await notLoggedNow(server, `PROBE event remove ${player.username}`, 300);
});

test('right-clicking an exam block does not place or use what is in hand', async ({ player, server }) => {
    const at = await examBlock(player, 'smoke', 'Smoke Test');
    await server.execute(`give ${player.username} minecraft:stone 1`);
    await sleep(500);
    const dialog = await open(player, at);
    expect(dialog.title).toBe('Smoke Test - Question 1 / 2');
    // The click was cancelled, so the stone is still in hand and nowhere beside the block.
    expect(player.bot.inventory.items().some(item => item.name === 'stone')).toBe(true);
    expect(await serverBlock(server, { x: at.x - 1, y: at.y, z: at.z })).toBe('AIR');
});

test('an exam block whose exam is gone says so when clicked', FULL, async ({ player, server, env }) => {
    const at = await examBlock(player, 'survivor', 'Survivor');
    // Rewritten from the outside, as an operator who renamed the exam would; then reloaded.
    const fs = await import('node:fs');
    const path = await import('node:path');
    const { examsFolder } = await import('../support/paths.js');
    const file = path.join(examsFolder(env), 'exams', 'zz-broken.yml');
    const original = fs.readFileSync(file, 'utf8');
    fs.writeFileSync(file, original.replace(/^survivor:/m, 'survivor-renamed:'));
    try {
        await server.execute('exams reload');
        await click(player, at);
        await expect(player).toHaveReceivedMessage(message('block.unknown-exam', { exam: 'survivor' }));
    } finally {
        fs.writeFileSync(file, original);
        await server.execute('exams reload');
    }
});
