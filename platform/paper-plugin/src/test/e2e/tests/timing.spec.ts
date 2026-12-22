import { expect, sleep } from '@plugwright/runner';
import { closedAfter, press } from '../lib/dialogs.js';
import { grantPermission } from '../support/console.js';
import { ENVIRONMENTS, testIn } from '../support/envs.js';
import { answerAndFollow, answerLast, answers, click, examBlock, letterOf, lines, open, prompt, take } from '../support/exams.js';
import { loggedNow, notLoggedNow } from '../support/log.js';
import { fragment, message, pattern, title } from '../support/text.js';

const test = testIn([ENVIRONMENTS.vault]);

test('a timed exam says how long there is and shows the time left on every question', async ({ player }) => {
    const at = await examBlock(player, 'timed', 'Timed');
    const first = await open(player, at);
    await expect(player).toHaveReceivedMessage(message('start.time-limit', { exam: 'Timed', time: message('duration.seconds', { seconds: 4 }) }));
    expect(lines(first)).toContain(message('dialog.time-left', { time: message('duration.seconds', { seconds: 4 }) }));
    await sleep(1200);
    const second = await answerAndFollow(player, first, 'Right');
    const left = lines(second).find(line => pattern('dialog.time-left', { time: fragment('duration.seconds', { seconds: /[23]/ }) }).test(line));
    expect(left).toBeDefined();
    await answerLast(player, second, 'Right');
    await expect(player).toHaveReceivedMessage(message('result.passed', { exam: 'Timed' }));
});

test('when the time is up the exam ends timed out, scored on what was answered', async ({ player, server }) => {
    const at = await examBlock(player, 'timed', 'Timed');
    const first = await open(player, at);
    const second = await answerAndFollow(player, first, 'Right');
    await closedAfter(player.bot, () => expect(player).toHaveReceivedMessage(message('result.timed-out', { exam: 'Timed' }), { timeout: 6000 }));
    await expect(player).toHaveReceivedMessage(message('result.score', { score: 50 }));
    await loggedNow(server, `PROBE event conclude ${player.username} timed TIMED_OUT score=0.50 passed=false answered=1/2`);
    // The dialog is closed, and a press sent just before that answers nothing.
    player.clearMessages();
    await press(player.bot, second.buttons[0]);
    await expect(player).toHaveReceivedMessage(message('answer.not-taking-exam'));
});

test('a time limit is kept in real time while the server ticks faster', async ({ player, server }) => {
    const at = await examBlock(player, 'timed', 'Timed');
    await server.execute('tick rate 100');
    try {
        await open(player, at);
        // Its 4 seconds are 80 ticks, which at this rate are over in less than one.
        await notLoggedNow(server, `PROBE event conclude ${player.username} timed`, 2000);
        await loggedNow(server, `PROBE event conclude ${player.username} timed TIMED_OUT`, 4000);
    } finally {
        await server.execute('tick rate 20');
    }
});

test('a time limit over a minute reads in minutes and seconds', async ({ player }) => {
    const at = await examBlock(player, 'long-timed', 'Long Timed');
    await open(player, at);
    await expect(player).toHaveReceivedMessage(message('start.time-limit', { exam: 'Long Timed', time: message('duration.minutes', { minutes: 2, seconds: 5 }) }));
});

test('after an attempt that does not pass, a retake waits for the cooldown', async ({ player }) => {
    const at = await examBlock(player, 'cooldown', 'Cooldown');
    await take(player, at, 'Wrong');
    await expect(player).toHaveReceivedMessage(message('result.failed', { exam: 'Cooldown' }));
    await click(player, at);
    await expect(player).toHaveReceivedMessage(pattern('start.cooldown', { exam: 'Cooldown', time: fragment('duration.seconds', { seconds: /[45]/ }) }));
    await sleep(5000);
    const again = await open(player, at);
    expect(again.title).toBe(title('Cooldown', 1, 1));
});

test('a cancelled attempt starts the cooldown too, so cancelling is no free look', async ({ player }) => {
    const at = await examBlock(player, 'cooldown', 'Cooldown');
    await open(player, at);
    player.chat('/exams cancel');
    await expect(player).toHaveReceivedMessage(message('cancel.cancelled'));
    await click(player, at);
    await expect(player).toHaveReceivedMessage(pattern('start.cooldown', { exam: 'Cooldown', time: fragment('duration.seconds', { seconds: /[45]/ }) }));
});

test('a pass starts no cooldown', async ({ player }) => {
    const at = await examBlock(player, 'cooldown', 'Cooldown');
    await take(player, at, 'Right');
    await expect(player).toHaveReceivedMessage(message('result.passed', { exam: 'Cooldown' }));
    const again = await open(player, at);
    expect(again.title).toBe(title('Cooldown', 1, 1));
});

test('a cooldown of days reads in days, hours and minutes', async ({ player }) => {
    const at = await examBlock(player, 'long-cooldown', 'Long Cooldown');
    await take(player, at, 'Wrong');
    await click(player, at);
    // 200000 seconds is 2 days, 7 hours and 33 minutes and 20 seconds.
    await expect(player).toHaveReceivedMessage(pattern('start.cooldown', { exam: 'Long Cooldown', time: fragment('duration.days', { days: 2, hours: 7, minutes: /3[23]/ }) }));
});

/** Prerequisites as the start message lists them. */
function needed(...names: string[]): string {
    return names.join(message('start.prerequisite-separator'));
}

test('prerequisites are listed by name until each is passed', async ({ player }) => {
    const advanced = await examBlock(player, 'prereq-advanced', 'Advanced Exam');
    const base = await examBlock(player, 'prereq-base', 'Base Exam');
    const other = await examBlock(player, 'prereq-other', 'Other Base');
    await click(player, advanced);
    await expect(player).toHaveReceivedMessage(message('start.missing-prerequisites', { exams: needed('Base Exam', 'Other Base') }));
    // A failed attempt is not a pass.
    await take(player, base, 'Wrong');
    await expect(player).toHaveReceivedMessage(message('result.failed', { exam: 'Base Exam' }));
    player.clearMessages();
    await click(player, advanced);
    await expect(player).toHaveReceivedMessage(message('start.missing-prerequisites', { exams: needed('Base Exam', 'Other Base') }));
    await take(player, base, 'Right');
    await expect(player).toHaveReceivedMessage(message('result.passed', { exam: 'Base Exam' }));
    player.clearMessages();
    await click(player, advanced);
    await expect(player).toHaveReceivedMessage(message('start.missing-prerequisites', { exams: needed('Other Base') }));
    await take(player, other, 'Right');
    const opened = await open(player, advanced);
    expect(opened.title).toBe(title('Advanced Exam', 1, 1));
});

test("a prerequisite's permission counts as its pass, as passes from 1.x do", async ({ player, server }) => {
    const ghost = await examBlock(player, 'prereq-ghost', 'Ghost Prerequisite');
    await click(player, ghost);
    // No exam is called ghost-exam, so its id stands in for its name.
    await expect(player).toHaveReceivedMessage(message('start.missing-prerequisites', { exams: 'ghost-exam' }));
    await grantPermission(server, player, 'exams.exam.ghost-exam');
    const opened = await open(player, ghost);
    expect(opened.title).toBe(title('Ghost Prerequisite', 1, 1));
});

test('a pooled exam asks three different questions from its pool, numbered of three', async ({ player }) => {
    const at = await examBlock(player, 'pooled', 'Pooled');
    let dialog = await open(player, at);
    const asked: string[] = [];
    for (let i = 1; i <= 3; i++) {
        expect(dialog.title).toBe(title('Pooled', i, 3));
        asked.push(prompt(dialog));
        if (i < 3) dialog = await answerAndFollow(player, dialog, [...answers(dialog).values()].find(answer => /^(Right|All of the above)$/.test(answer))!);
    }
    expect(new Set(asked).size).toBe(3);
    for (const question of asked) expect(question).toMatch(/^Pool [1-6]/);
});

test('shuffled answers move between attempts, and a pinned question keeps its order', async ({ player }) => {
    const at = await examBlock(player, 'pooled', 'Pooled');
    const rightLetters = new Set<string>();
    let pinnedSeen = 0;
    for (let attempt = 0; attempt < 8; attempt++) {
        let dialog = await open(player, at);
        for (let i = 0; i < 3; i++) {
            const pinned = prompt(dialog) === 'Pool 6 pinned';
            if (pinned) {
                pinnedSeen++;
                expect([...answers(dialog)]).toEqual([['A', 'Wrong a'], ['B', 'Wrong b'], ['C', 'Wrong c'],
                    ['D', 'All of the above']]);
            } else {
                rightLetters.add(letterOf(dialog, 'Right'));
            }
            const choice = pinned ? 'All of the above' : 'Right';
            if (i < 2) dialog = await answerAndFollow(player, dialog, choice);
            else await answerLast(player, dialog, choice);
        }
        await expect(player).toHaveReceivedMessage(message('result.passed', { exam: 'Pooled' }));
        player.clearMessages();
    }
    // Eight attempts of three questions: the right answer has not sat under one letter every time.
    expect(rightLetters.size).toBeGreaterThan(1);
    // Three of six questions, eight times: the pinned one came up (a 1 in 2^8 chance of a false failure is too much,
    // so this only reports).
    console.log(`pinned question asked ${pinnedSeen} times in 8 attempts`);
});

test('an exam that is not shuffled shows its answers in file order every time', async ({ player }) => {
    const at = await examBlock(player, 'smoke', 'Smoke Test');
    for (let attempt = 0; attempt < 3; attempt++) {
        const dialog = await open(player, at);
        expect([...answers(dialog)]).toEqual([['A', 'Wrong A'], ['B', 'Right']]);
        player.chat('/exams cancel');
        await expect(player).toHaveReceivedMessage(message('cancel.cancelled'));
        player.clearMessages();
    }
});
