import { expect, sleep } from '@plugwright/runner';
import { grantPermission, papi } from '../support/console.js';
import { ENVIRONMENTS, testIn } from '../support/envs.js';
import { answerAndFollow, examBlock, open, take } from '../support/exams.js';
import { message } from '../support/text.js';

const test = testIn([ENVIRONMENTS.vault]);

test('before any attempt: not passed, no attempts, no best, no cooldown', async ({ player, server }) => {
    const name = player.username!;
    expect(await papi(server, name, '[%exams_passed_smoke%]')).toBe('[false]');
    expect(await papi(server, name, '[%exams_attempts_smoke%]')).toBe('[0]');
    expect(await papi(server, name, '[%exams_best_smoke%]')).toBe('[]');
    expect(await papi(server, name, '[%exams_cooldown_cooldown%]')).toBe('[0]');
});

test('after a fail and then a pass: attempts count both, best is the pass, passed is true', async ({ player, server }) => {
    const name = player.username!;
    const at = await examBlock(player, 'smoke', 'Smoke Test');
    await take(player, at, 'Wrong A', 'Right');
    await expect(player).toHaveReceivedMessage(message('result.failed', { exam: 'Smoke Test' }));
    await sleep(300);
    expect(await papi(server, name, '[%exams_attempts_smoke%|%exams_best_smoke%|%exams_passed_smoke%]')).toBe('[1|50|false]');
    await take(player, at, 'Right', 'Right');
    await expect(player).toHaveReceivedMessage(message('result.passed', { exam: 'Smoke Test' }));
    await sleep(300);
    expect(await papi(server, name, '[%exams_attempts_smoke%|%exams_best_smoke%|%exams_passed_smoke%]')).toBe('[2|100|true]');
    // Read back from the database on the next join, the record says the same as it did in memory.
    await player.rejoin();
    await sleep(1000);
    expect(await papi(server, name, '[%exams_attempts_smoke%|%exams_best_smoke%|%exams_passed_smoke%]')).toBe('[2|100|true]');
});

test('the record read from the database counts cancelled and abandoned attempts as memory did', async ({ player, server }) => {
    const name = player.username!;
    const at = await examBlock(player, 'smoke', 'Smoke Test');
    await answerAndFollow(player, await open(player, at), 'Right');
    player.chat('/exams cancel');
    await expect(player).toHaveReceivedMessage(message('cancel.cancelled'));
    await open(player, at);
    await player.rejoin();
    await sleep(1000);
    // A cancel and an abandon: two attempts, neither scored, neither a pass.
    expect(await papi(server, name, '[%exams_attempts_smoke%|%exams_best_smoke%|%exams_passed_smoke%]')).toBe('[2||false]');
});

test('a cancelled attempt counts as an attempt but has no score for the best', async ({ player, server }) => {
    const name = player.username!;
    const at = await examBlock(player, 'smoke', 'Smoke Test');
    await answerAndFollow(player, await open(player, at), 'Right');
    player.chat('/exams cancel');
    await expect(player).toHaveReceivedMessage(message('cancel.cancelled'));
    await sleep(300);
    expect(await papi(server, name, '[%exams_attempts_smoke%|%exams_best_smoke%]')).toBe('[1|]');
});

test('the cooldown placeholder counts down in whole seconds', async ({ player, server }) => {
    const name = player.username!;
    const at = await examBlock(player, 'cooldown', 'Cooldown');
    await take(player, at, 'Wrong');
    await expect(player).toHaveReceivedMessage(message('result.failed', { exam: 'Cooldown' }));
    const left = Number((await papi(server, name, '[%exams_cooldown_cooldown%]')).slice(1, -1));
    expect(left).toBeGreaterThanOrEqual(3);
    expect(left).toBeLessThanOrEqual(5);
    await sleep(5500);
    expect(await papi(server, name, '[%exams_cooldown_cooldown%]')).toBe('[0]');
});

test("passed reads the exam's permission as a pass, as 1.x granted it", async ({ player, server }) => {
    const name = player.username!;
    await grantPermission(server, player, 'exams.exam.second');
    expect(await papi(server, name, '[%exams_passed_second%|%exams_attempts_second%]')).toBe('[true|0]');
});

test('an unknown exam reads as empty, and a malformed placeholder is left alone', async ({ player, server }) => {
    const name = player.username!;
    expect(await papi(server, name, '[%exams_passed_no-such-exam%]')).toBe('[]');
    for (const text of ['%exams_passed%', '%exams_passed_%', '%exams__smoke%', '%exams_score_smoke%', '%exams_%']) {
        expect(await papi(server, name, `[${text}]`)).toBe(`[${text}]`);
    }
});

test('an id with an underscore is not taken for the exam before the underscore', async ({ player, server }) => {
    // "smoke" is an exam and would read [0]; "smoke_two" is none, so it reads as empty.
    expect(await papi(server, player.username!, '[%exams_attempts_smoke_two%]')).toBe('[]');
});

test('a player who is not online has no record to read', async ({ server, createPlayer }) => {
    const other = await createPlayer();
    const otherName = other.username!;
    other.bot.quit();
    await sleep(1000);
    expect(await papi(server, otherName, '[%exams_attempts_smoke%]')).toBe('[]');
});
