import { expect } from '@plugwright/runner';
import { ENVIRONMENTS, testIn } from '../support/envs.js';
import type { ServerWrapper } from '@plugwright/runner';
import { message } from '../support/text.js';
import { answerAndFollow, answerLast, examBlock, open } from '../support/exams.js';
import { sleep } from '../support/world.js';

const test = testIn([ENVIRONMENTS.vault]);

/** What PlaceholderAPI fills a text with for a player, from the console. */
async function parse(server: ServerWrapper, name: string, text: string): Promise<string> {
    const answer = await server.execute(`papi parse ${name} ${text}`);
    return answer.replace(/§./g, '').trim();
}

test('before any attempt: not passed, no attempts, no best, no cooldown', async ({ player, server }) => {
    const name = player.username!;
    expect(await parse(server, name, '[%exams_passed_smoke%]')).toBe('[false]');
    expect(await parse(server, name, '[%exams_attempts_smoke%]')).toBe('[0]');
    expect(await parse(server, name, '[%exams_best_smoke%]')).toBe('[]');
    expect(await parse(server, name, '[%exams_cooldown_cooldown%]')).toBe('[0]');
});

test('after a fail and then a pass: attempts count both, best is the pass, passed is true', async ({ player, server }) => {
    const name = player.username!;
    const at = await examBlock(player, 'smoke', 'Smoke Test');
    await answerLast(player, await answerAndFollow(player, await open(player, at), 'Wrong A'), 'Right');
    await expect(player).toHaveReceivedMessage(message('result.failed', { exam: 'Smoke Test' }));
    await sleep(300);
    expect(await parse(server, name, '[%exams_attempts_smoke%|%exams_best_smoke%|%exams_passed_smoke%]')).toBe('[1|50|false]');
    await answerLast(player, await answerAndFollow(player, await open(player, at), 'Right'), 'Right');
    await expect(player).toHaveReceivedMessage(message('result.passed', { exam: 'Smoke Test' }));
    await sleep(300);
    expect(await parse(server, name, '[%exams_attempts_smoke%|%exams_best_smoke%|%exams_passed_smoke%]')).toBe('[2|100|true]');
    // Read back from the database on the next join, the record says the same as it did in memory.
    await player.rejoin();
    await sleep(1000);
    expect(await parse(server, name, '[%exams_attempts_smoke%|%exams_best_smoke%|%exams_passed_smoke%]')).toBe('[2|100|true]');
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
    expect(await parse(server, name, '[%exams_attempts_smoke%|%exams_best_smoke%|%exams_passed_smoke%]')).toBe('[2||false]');
});

test('a cancelled attempt counts as an attempt but has no score for the best', async ({ player, server }) => {
    const name = player.username!;
    const at = await examBlock(player, 'smoke', 'Smoke Test');
    await answerAndFollow(player, await open(player, at), 'Right');
    player.chat('/exams cancel');
    await expect(player).toHaveReceivedMessage(message('cancel.cancelled'));
    await sleep(300);
    expect(await parse(server, name, '[%exams_attempts_smoke%|%exams_best_smoke%]')).toBe('[1|]');
});

test('the cooldown placeholder counts down in whole seconds', async ({ player, server }) => {
    const name = player.username!;
    const at = await examBlock(player, 'cooldown', 'Cooldown');
    await answerLast(player, await open(player, at), 'Wrong');
    await expect(player).toHaveReceivedMessage(message('result.failed', { exam: 'Cooldown' }));
    const left = Number((await parse(server, name, '[%exams_cooldown_cooldown%]')).slice(1, -1));
    expect(left).toBeGreaterThanOrEqual(3);
    expect(left).toBeLessThanOrEqual(5);
    await sleep(5500);
    expect(await parse(server, name, '[%exams_cooldown_cooldown%]')).toBe('[0]');
});

test("passed reads the exam's permission as a pass, as 1.x granted it", async ({ player, server }) => {
    const name = player.username!;
    await server.execute(`lp user ${name} permission set exams.exam.second true`);
    await sleep(500);
    expect(await parse(server, name, '[%exams_passed_second%|%exams_attempts_second%]')).toBe('[true|0]');
});

test('an unknown exam reads as empty, and a malformed placeholder is left alone', async ({ player, server }) => {
    const name = player.username!;
    expect(await parse(server, name, '[%exams_passed_no-such-exam%]')).toBe('[]');
    for (const text of ['%exams_passed%', '%exams_passed_%', '%exams__smoke%', '%exams_score_smoke%', '%exams_%']) {
        expect(await parse(server, name, `[${text}]`)).toBe(`[${text}]`);
    }
});

test('an exam id with underscores is read whole after the first one', async ({ player, server }) => {
    // Every fixture id uses hyphens; an id with an underscore reads as unknown, not as another exam.
    expect(await parse(server, player.username!, '[%exams_passed_prereq_base%]')).toBe('[]');
});

test('a player who is not online has no record to read', async ({ player, server, createPlayer }) => {
    const other = await createPlayer();
    const otherName = other.username!;
    other.bot.quit();
    await sleep(1000);
    expect(await parse(server, otherName, '[%exams_attempts_smoke%]')).toBe('[]');
    void player;
});
