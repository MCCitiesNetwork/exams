import { expect, sleep } from '@plugwright/runner';
import { grantPermission, probe } from '../support/console.js';
import { ENVIRONMENTS, testIn } from '../support/envs.js';
import { answerLast, click, examBlock, open, take } from '../support/exams.js';
import { PREFIX, message, title } from '../support/text.js';

const test = testIn([ENVIRONMENTS.vault]);

test("a permission requirement needing every node fails with the exam's own message until both are held", async ({ player, server }) => {
    const at = await examBlock(player, 'perm-all', 'Permission All');
    await click(player, at);
    await expect(player).toHaveReceivedMessage(`${PREFIX} You need both e2e nodes.`, { strict: true });
    await grantPermission(server, player, 'e2e.req.one');
    player.clearMessages();
    await click(player, at);
    await expect(player).toHaveReceivedMessage(`${PREFIX} You need both e2e nodes.`, { strict: true });
    await grantPermission(server, player, 'e2e.req.two');
    expect((await open(player, at)).title).toBe(title('Permission All', 1, 1));
});

test('a permission requirement needing any node passes with one, and has the shipped message without one', async ({ player, server }) => {
    const at = await examBlock(player, 'perm-any', 'Permission Any');
    await click(player, at);
    await expect(player).toHaveReceivedMessage(message('requirement.not-met'));
    await grantPermission(server, player, 'e2e.req.two');
    expect((await open(player, at)).title).toBe(title('Permission Any', 1, 1));
});

test("a statistic requirement compares strictly, and 1.x's %placeholders% fill in", async ({ player, server }) => {
    const at = await examBlock(player, 'stat-jumps', 'Jumper');
    expect(await probe(server, `stat ${player.username} JUMP 5`)).toBe(`stat ${player.username} JUMP 5`);
    await click(player, at);
    await expect(player).toHaveReceivedMessage(`Jumps must be ${message('requirement.operator.greater-than')} 10; you have 5.`, { strict: true });
    await probe(server, `stat ${player.username} JUMP 10`);
    player.clearMessages();
    await click(player, at);
    await expect(player).toHaveReceivedMessage(`Jumps must be ${message('requirement.operator.greater-than')} 10; you have 10.`, { strict: true });
    await probe(server, `stat ${player.username} JUMP 11`);
    expect((await open(player, at)).title).toBe(title('Jumper', 1, 1));
});

test('a play-time requirement words the time to play', async ({ player, server }) => {
    const at = await examBlock(player, 'stat-playtime', 'Veteran');
    await probe(server, `stat ${player.username} PLAY_ONE_MINUTE 100`);
    await click(player, at);
    // The statistic keeps counting while the bot is online.
    await expect(player).toHaveReceivedMessage(
        new RegExp(`^Play for ${message('duration.hours', { hours: 1, minutes: 0 })} first \\(you have 1\\d\\d ticks\\)\\.$`));
    await probe(server, `stat ${player.username} PLAY_ONE_MINUTE 72001`);
    expect((await open(player, at)).title).toBe(title('Veteran', 1, 1));
});

test('a requirement the file got wrong stops the exam with one message each, never lets it through', async ({ player }) => {
    const typed = await examBlock(player, 'stat-typed', 'Typed Statistic');
    await click(player, typed);
    await expect(player).toHaveReceivedMessage(message('requirement.misconfigured'));
    player.clearMessages();
    const bad = await examBlock(player, 'bad-operator', 'Bad Operator');
    await click(player, bad);
    await expect(player).toHaveReceivedMessage(message('requirement.misconfigured'));
    await sleep(500);
    const count = player.messageBuffer.slice().filter(line => line === message('requirement.misconfigured')).length;
    expect(count).toBe(2);
});

test("a placeholder requirement reads Exams' own placeholders through PlaceholderAPI", async ({ player }) => {
    const smoke = await examBlock(player, 'smoke', 'Smoke Test');
    const gated = await examBlock(player, 'placeholder-name', 'Placeholder Name');
    // No attempts at smoke yet: 0 equals 0.
    const first = await open(player, gated);
    expect(first.title).toBe(title('Placeholder Name', 1, 1));
    await answerLast(player, first, 'Right');
    await expect(player).toHaveReceivedMessage(message('result.passed', { exam: 'Placeholder Name' }));
    await take(player, smoke, 'Right', 'Right');
    await expect(player).toHaveReceivedMessage(message('result.passed', { exam: 'Smoke Test' }));
    player.clearMessages();
    await click(player, gated);
    await expect(player).toHaveReceivedMessage(message('requirement.placeholder-not-met',
        { placeholder: '%exams_attempts_smoke%', operator: message('requirement.operator.equal'), required: '0', actual: '1' }));
});

test('a placeholder no expansion knows never passes, even compared with itself', async ({ player }) => {
    const at = await examBlock(player, 'placeholder-unknown', 'Unknown Placeholder');
    await click(player, at);
    await expect(player).toHaveReceivedMessage(message('requirement.placeholder-not-met', {
        placeholder: '%nosuchexpansion_value%', operator: message('requirement.operator.equal'), required: '%nosuchexpansion_value%',
        actual: '%nosuchexpansion_value%',
    }));
});

test('every requirement that fails is listed, in file order', async ({ player }) => {
    const at = await examBlock(player, 'many-requirements', 'Many Requirements');
    await click(player, at);
    await expect(player).toHaveReceivedMessage('Second: not enough jumps.');
    const shown = player.messageBuffer.slice();
    expect(shown.indexOf('First: no permission.')).toBeGreaterThan(-1);
    expect(shown.indexOf('First: no permission.')).toBeLessThan(shown.indexOf('Second: not enough jumps.'));
});

test('an operator meets a permission requirement: undeclared nodes default to op', async ({ player }) => {
    const at = await examBlock(player, 'perm-all', 'Permission All');
    await player.makeOp();
    expect((await open(player, at)).title).toBe(title('Permission All', 1, 1));
});

test('a statistic below a value passes under it and fails at it, with the operator worded', async ({ player, server }) => {
    const at = await examBlock(player, 'stat-deaths', 'Careful');
    await probe(server, `stat ${player.username} DEATHS 3`);
    await click(player, at);
    await expect(player).toHaveReceivedMessage(
        `Deaths must be ${message('requirement.operator.less-than')} 3; you have 3.`, { strict: true });
    await probe(server, `stat ${player.username} DEATHS 2`);
    expect((await open(player, at)).title).toBe(title('Careful', 1, 1));
});
