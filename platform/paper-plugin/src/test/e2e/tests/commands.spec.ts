import { expect } from '@plugwright/runner';
import { ENVIRONMENTS, testIn } from '../support/envs.js';
import { PREFIX, consoleText, message } from '../support/text.js';
import { examBlock, open } from '../support/exams.js';
import { GROUND, blockIs, lot, placeStone, standBefore } from '../support/world.js';
import { LOADED_EXAMS } from '../support/fixtures.js';

const test = testIn([ENVIRONMENTS.vault]);

test('/exams alone shows how to use it', async ({ player }) => {
    player.chat('/exams');
    await expect(player).toHaveReceivedMessage(message('common.usage'));
});

test('/exam is an alias of /exams', async ({ player }) => {
    player.chat('/exam');
    await expect(player).toHaveReceivedMessage(message('common.usage'));
});

test('/exams list shows every exam by id with its fee, MiniMessage names rendered', async ({ player }) => {
    player.chat('/exams list');
    await expect(player).toHaveReceivedMessage(message('list.header'));
    for (const [name, amount] of [
        ['Smoke Test', '0.00'], ['Paid Exam', '100.00'], ['Refundable', '25.50'], ['Rounded', '12.35'],
        ['Tiny Fee', '0.00'], ['Expensive', '1,234,567.89'], ['Fancy Exam', '0.00'], ['Survivor', '0.00'],
    ]) {
        await expect(player).toHaveReceivedMessage(message('list.row', { exam: name, amount }), { strict: true });
    }
    // Skipped exams are not listed, nor is the copy of smoke, nor a .yaml file.
    await expect(player).not.toHaveReceivedMessage('Duplicate Smoke', { timeout: 500 });
    await expect(player).not.toHaveReceivedMessage('No Questions', { timeout: 500 });
    await expect(player).not.toHaveReceivedMessage('Not A yml File', { timeout: 500 });
});

test('/exams list is ordered by exam id', async ({ player }) => {
    player.chat('/exams list');
    await expect(player).toHaveReceivedMessage(message('list.row', { exam: 'Survivor', amount: '0.00' }));
    const rows = player.messageBuffer.slice().filter(line => line.startsWith('- '));
    const alphabet = rows.findIndex(line => line.includes('Alphabet'));
    const anything = rows.findIndex(line => line.includes('Anything Goes'));
    const survivor = rows.findIndex(line => line.includes('Survivor'));
    expect(rows).toHaveLength(LOADED_EXAMS);
    expect(alphabet).toBeLessThan(anything);
    expect(anything).toBeLessThan(survivor);
});

test('the console can list exams but not take one', async ({ server }) => {
    const listed = await server.execute('exams list');
    expect(listed).toContain('Smoke Test');
    for (const command of ['exams show', 'exams cancel', 'exams history', 'exams a', 'exams answer a', 'exams create smoke', 'exams remove']) {
        expect(consoleText(await server.execute(command))).toContain(message('common.players-only'));
    }
});

test('answering, showing and cancelling with no exam open say so', async ({ player }) => {
    for (const command of ['/exams a', '/exams answer B', '/exams show', '/exams cancel']) {
        player.chat(command);
        await expect(player).toHaveReceivedMessage(message('answer.not-taking-exam'));
        player.clearMessages();
    }
});

test('a player cannot use the staff commands', async ({ player }) => {
    // Brigadier hides the staff literals, and refuses them as answer letters too.
    for (const command of ['/exams reload', '/exams remove', '/exams create smoke', '/exams history Someone']) {
        player.chat(command);
        await expect(player).toHaveReceivedMessage('Incorrect argument for command');
        player.clearMessages();
    }
    await expect(player).not.toHaveReceivedMessage('EXAMS', { timeout: 500 });
});

test('/exams create names an exam that does not exist', async ({ player }) => {
    await player.makeOp();
    player.chat('/exams create no-such-exam');
    await expect(player).toHaveReceivedMessage(message('block.unknown-exam', { exam: 'no-such-exam' }));
});

test('/exams create and /exams remove need a block in reach', async ({ player }) => {
    await player.makeOp();
    const at = lot();
    await standBefore(player, at);
    // Straight up there is only sky.
    await player.bot.look(0, Math.PI / 2, true);
    await new Promise(resolve => setTimeout(resolve, 300));
    player.chat('/exams create smoke');
    await expect(player).toHaveReceivedMessage(message('block.no-block', { distance: 5 }));
    player.chat('/exams remove');
    await expect(player).toHaveReceivedMessage(message('block.no-block', { distance: 5 }));
});

test('a block out of reach does not count', async ({ player }) => {
    await player.makeOp();
    const at = lot();
    // At eye height, so a level look meets it and nothing nearer.
    await player.teleport(at.x - 7.5, GROUND, at.z + 0.5);
    await new Promise(resolve => setTimeout(resolve, 500));
    player.chat(`/setblock ${at.x} ${GROUND + 1} ${at.z} minecraft:stone`);
    await blockIs(player, { x: at.x, y: GROUND + 1, z: at.z }, 'stone');
    await player.bot.lookAt(player.bot.entity.position.offset(10, 1.62, 0), true);
    await new Promise(resolve => setTimeout(resolve, 300));
    player.chat('/exams create smoke');
    await expect(player).toHaveReceivedMessage(message('block.no-block', { distance: 5 }));
});

test('/exams remove on a block that starts nothing says so', async ({ player }) => {
    await player.makeOp();
    const at = lot();
    await placeStone(player, at);
    player.chat('/exams remove');
    await expect(player).toHaveReceivedMessage(message('block.not-an-exam-block'));
});

test('/exams reload reloads every exam', async ({ player }) => {
    await player.makeOp();
    player.chat('/exams reload');
    await expect(player).toHaveReceivedMessage(message('reload.done', { count: LOADED_EXAMS }));
});

test('the prefix is shown as the messages file has it', async ({ player }) => {
    player.chat('/exams');
    await expect(player).toHaveReceivedMessage(new RegExp(`^${PREFIX} `));
});

test('/exams create suggests exam ids', async ({ player }) => {
    await player.makeOp();
    const matches = await player.bot.tabComplete('/exams create pre');
    const ids = (matches as unknown[]).map(match => (typeof match === 'string' ? match : (match as { match: string }).match));
    expect(ids).toEqual(['prereq-advanced', 'prereq-base', 'prereq-ghost', 'prereq-other']);
});

test('an exam opened by a block still works after its text was taken by /exams reload', async ({ player }) => {
    const at = await examBlock(player, 'second', 'Second Exam');
    const dialog = await open(player, at);
    expect(dialog.title).toBe('Second Exam - Question 1 / 1');
    await player.makeOp();
    player.chat('/exams reload');
    await expect(player).toHaveReceivedMessage(message('reload.done', { count: LOADED_EXAMS }));
    await player.deOp();
    player.chat('/exams a');
    await expect(player).toHaveReceivedMessage(message('result.passed', { exam: 'Second Exam' }));
});
