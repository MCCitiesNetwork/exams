import { expect, sleep } from '@plugwright/runner';
import { serverBlock, withCancelled } from '../support/console.js';
import { ENVIRONMENTS, testIn } from '../support/envs.js';
import { click, examBlock, open, opensNothing } from '../support/exams.js';
import { withSurvivorRenamed } from '../support/files.js';
import { loggedNow, notLoggedNow } from '../support/log.js';
import { message, title } from '../support/text.js';
import { dig, digInCreative, lot, placeStone, rightClickOffHand, standBefore } from '../support/world.js';

const test = testIn([ENVIRONMENTS.vault]);

test('creating an exam block tells other plugins who, which exam and where', async ({ player, server }) => {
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
    expect(dialog.title).toBe(title('Smoke Test', 1, 2));
});

test('another plugin can stop an exam block being made', async ({ player, server }) => {
    await withCancelled(server, 'create', async () => {
        const at = lot();
        await player.makeOp();
        await placeStone(player, at);
        player.chat('/exams create smoke');
        await expect(player).toHaveReceivedMessage(message('block.blocked'));
        await player.deOp();
        await opensNothing(player, at);
    });
});

test('/exams remove takes the block away and it starts nothing', async ({ player, server }) => {
    const at = await examBlock(player, 'smoke', 'Smoke Test');
    await player.makeOp();
    player.chat('/exams remove');
    await expect(player).toHaveReceivedMessage(message('block.removed'));
    expect(await serverBlock(server, at)).toBe('AIR');
    await loggedNow(server, `PROBE event remove ${player.username} smoke at ${at.x},${at.y},${at.z}`);
    await placeStone(player, at);
    player.chat('/exams remove');
    await expect(player).toHaveReceivedMessage(message('block.not-an-exam-block'));
});

test('another plugin can stop an exam block being removed, by command or by breaking', async ({ player, server }) => {
    const at = await examBlock(player, 'smoke', 'Smoke Test');
    await withCancelled(server, 'remove', async () => {
        await player.makeOp();
        player.chat('/exams remove');
        await expect(player).toHaveReceivedMessage(message('block.blocked'));
        expect(await serverBlock(server, at)).toBe('STONE');
        await player.setGameMode('creative');
        await digInCreative(player, at);
        await sleep(500);
        expect(await serverBlock(server, at)).toBe('STONE');
    });
    await player.deOp();
    const dialog = await open(player, at);
    expect(dialog.title).toBe(title('Smoke Test', 1, 2));
});

test('a break another plugin stops after Exams allowed it leaves the exam block working', async ({ player, server }) => {
    const at = await examBlock(player, 'smoke', 'Smoke Test');
    await withCancelled(server, 'break', async () => {
        await player.makeOp();
        await player.setGameMode('creative');
        await digInCreative(player, at);
        // Exams allowed it, so what kept the block is the other plugin.
        await loggedNow(server, `PROBE event remove ${player.username} smoke at ${at.x},${at.y},${at.z}`);
        expect(await serverBlock(server, at)).toBe('STONE');
    });
    await player.deOp();
    const dialog = await open(player, at);
    expect(dialog.title).toBe(title('Smoke Test', 1, 2));
});

test('an operator breaking an exam block removes it', async ({ player, server }) => {
    const at = await examBlock(player, 'smoke', 'Smoke Test');
    await player.makeOp();
    await player.setGameMode('creative');
    await dig(player, at);
    await loggedNow(server, `PROBE event remove ${player.username} smoke at ${at.x},${at.y},${at.z}`);
    await placeStone(player, at);
    player.chat('/exams remove');
    await expect(player).toHaveReceivedMessage(message('block.not-an-exam-block'));
});

test('a player cannot break an exam block', async ({ player, server }) => {
    const at = await examBlock(player, 'smoke', 'Smoke Test');
    // Creative breaks at once, so the break is decided by Exams alone.
    await player.setGameMode('creative');
    await dig(player, at);
    await notLoggedNow(server, `PROBE event remove ${player.username}`, 800);
    expect(await serverBlock(server, at)).toBe('STONE');
});

test('right-clicking an exam block does not place or use what is in hand', async ({ player, server }) => {
    const at = await examBlock(player, 'smoke', 'Smoke Test');
    await player.giveItem('stone');
    const dialog = await open(player, at);
    expect(dialog.title).toBe(title('Smoke Test', 1, 2));
    // The click was cancelled, so the stone is still in hand and nowhere on the block.
    expect(player.bot.inventory.items().some(item => item.name === 'stone')).toBe(true);
    expect(await serverBlock(server, { x: at.x, y: at.y + 1, z: at.z })).toBe('AIR');
});

test('right-clicking an exam block does not use what is in the off hand either', async ({ player, server }) => {
    const above = (block: { x: number; y: number; z: number }) => ({ ...block, y: block.y + 1 });
    const offHandClick = async (at: { x: number; y: number; z: number }) => {
        await standBefore(player, at);
        // EssentialsX has an /item of its own.
        await server.execute(`minecraft:item replace entity ${player.username} weapon.offhand with minecraft:stone`);
        await rightClickOffHand(player, at);
        await sleep(300);
    };
    // On any other stone the same click places the block, so it would show here too.
    const plain = lot();
    await player.makeOp();
    await placeStone(player, plain);
    await player.deOp();
    await offHandClick(plain);
    expect(await serverBlock(server, above(plain))).toBe('STONE');

    const at = await examBlock(player, 'smoke', 'Smoke Test');
    await offHandClick(at);
    expect(await serverBlock(server, above(at))).toBe('AIR');
    // Nor does the off hand start the exam: the main hand's click does.
    await notLoggedNow(server, `PROBE event commence ${player.username}`, 0);
});

test('a click another plugin refuses starts no exam', async ({ player, server }) => {
    const at = await examBlock(player, 'smoke', 'Smoke Test');
    await withCancelled(server, 'click', () => opensNothing(player, at));
    await notLoggedNow(server, `PROBE event commence ${player.username}`, 0);
    expect((await open(player, at)).title).toBe(title('Smoke Test', 1, 2));
});

test('an exam whose id has an apostrophe, an accent and a space can be given a block', async ({ player }) => {
    const at = await examBlock(player, "driver's tést", 'Odd Id');
    expect((await open(player, at)).title).toBe(title('Odd Id', 1, 1));
});

test('an exam block whose exam is gone says so when clicked', async ({ player, server, env }) => {
    const at = await examBlock(player, 'survivor', 'Survivor');
    await withSurvivorRenamed(server, env, async () => {
        await click(player, at);
        await expect(player).toHaveReceivedMessage(message('block.unknown-exam', { exam: 'survivor' }));
    });
});
