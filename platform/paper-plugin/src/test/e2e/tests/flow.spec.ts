import { expect } from '@plugwright/runner';
import { RUNNING, testIn } from '../support/envs.js';
import { message } from '../support/text.js';
import { answerAll, answerAndFollow, answerLast, answers, click, examBlock, letterOf, lines, open, prompt } from '../support/exams.js';
import { probe } from '../support/console.js';
import { linesNow, loggedNow, notLoggedNow } from '../support/log.js';
import { sleep } from '../support/world.js';
import { forgetDialogs, nextDialog, press, sendClick } from '../lib/dialogs.js';

const test = testIn(RUNNING);

const FULL = { requires: { consoleOutput: 'full' as const } };

test('the question dialog shows the exam, the question, lettered answers and how to come back', async ({ player }) => {
    const at = await examBlock(player, 'smoke', 'Smoke Test');
    const dialog = await open(player, at);
    expect(dialog.title).toBe(message('dialog.title', { exam: 'Smoke Test', index: 1, count: 2 }));
    expect(lines(dialog)).toEqual([
        message('dialog.prompt', { question: 'First question' }),
        '',
        message('dialog.answers-header'),
        message('dialog.choice', { letter: 'A', answer: 'Wrong A' }),
        message('dialog.choice', { letter: 'B', answer: 'Right' }),
        '',
        message('dialog.footer'),
    ]);
    expect(dialog.buttons.map(button => button.label)).toEqual(
        [message('dialog.answer-button', { letter: 'A' }), message('dialog.answer-button', { letter: 'B' })]);
    expect(dialog.buttons.every(button => button.tooltip === message('dialog.answer-tooltip'))).toBe(true);
    expect(dialog.exit?.label).toBe(message('dialog.save-exit'));
    expect(dialog.exit?.tooltip).toBe(message('dialog.save-exit-tooltip'));
    // Save & Exit only closes the screen: it sends nothing the server must handle.
    expect(dialog.exit?.action).toBeNull();
});

test('every right answer passes, with the score, the result and both events', FULL, async ({ player, server }) => {
    const at = await examBlock(player, 'smoke', 'Smoke Test');
    const first = await open(player, at);
    await loggedNow(server, `PROBE event commence ${player.username} smoke questions=2`);
    const second = await answerAndFollow(player, first, 'Right');
    expect(second.title).toBe('Smoke Test - Question 2 / 2');
    expect(prompt(second)).toBe('Second question');
    await answerLast(player, second, 'Right');
    await expect(player).toHaveReceivedMessage(message('result.score', { score: 100 }));
    await expect(player).toHaveReceivedMessage(message('result.passed', { exam: 'Smoke Test' }));
    await loggedNow(server, `PROBE event conclude ${player.username} smoke PASSED score=1.00 passed=true answered=2/2`);
});

test('a wrong answer below the mark fails', FULL, async ({ player, server }) => {
    const at = await examBlock(player, 'smoke', 'Smoke Test');
    const first = await open(player, at);
    const second = await answerAndFollow(player, first, 'Wrong A');
    await answerLast(player, second, 'Right');
    await expect(player).toHaveReceivedMessage(message('result.score', { score: 50 }));
    await expect(player).toHaveReceivedMessage(message('result.failed', { exam: 'Smoke Test' }));
    await loggedNow(server, `PROBE event conclude ${player.username} smoke FAILED score=0.50 passed=false answered=2/2`);
});

test('a score exactly at the pass mark passes, and one question under it fails', async ({ player }) => {
    const at = await examBlock(player, 'quarters', 'Quarters');
    let wrong = 1;
    await answerAll(player, await open(player, at), () => (wrong-- > 0 ? 'Wrong' : 'Right'), 4);
    await expect(player).toHaveReceivedMessage(message('result.score', { score: 75 }));
    await expect(player).toHaveReceivedMessage(message('result.passed', { exam: 'Quarters' }));

    player.clearMessages();
    wrong = 2;
    await answerAll(player, await open(player, at), () => (wrong-- > 0 ? 'Wrong' : 'Right'), 4);
    await expect(player).toHaveReceivedMessage(message('result.score', { score: 50 }));
    await expect(player).toHaveReceivedMessage(message('result.failed', { exam: 'Quarters' }));
});

test('a pass mark of 0 passes with every answer wrong', async ({ player }) => {
    const at = await examBlock(player, 'anything-goes', 'Anything Goes');
    await answerLast(player, await open(player, at), 'Wrong');
    await expect(player).toHaveReceivedMessage(message('result.score', { score: 0 }));
    await expect(player).toHaveReceivedMessage(message('result.passed', { exam: 'Anything Goes' }));
});

test('/exams <letter> answers in either case, and /exams answer <letter> too', async ({ player }) => {
    const at = await examBlock(player, 'smoke', 'Smoke Test');
    const first = await open(player, at);
    const next = nextDialog(player.bot);
    player.chat(`/exams ${letterOf(first, 'Right').toLowerCase()}`);
    const second = await next;
    expect(second.title).toBe('Smoke Test - Question 2 / 2');
    player.chat(`/exams answer ${letterOf(second, 'Right')}`);
    await expect(player).toHaveReceivedMessage(message('result.passed', { exam: 'Smoke Test' }));
});

test('a letter the question does not have names the letters it takes, and answers nothing', FULL, async ({ player, server }) => {
    const at = await examBlock(player, 'smoke', 'Smoke Test');
    await open(player, at);
    for (const letter of ['C', 'z', 'AB', '1', '-', '_', 'a.']) {
        player.chat(`/exams ${letter}`);
        await expect(player).toHaveReceivedMessage(message('answer.no-such-answer', { first: 'A', last: 'B' }));
        player.clearMessages();
    }
    await notLoggedNow(server, `PROBE event conclude ${player.username}`, 300);
    const shown = nextDialog(player.bot);
    player.chat('/exams show');
    expect((await shown).title).toBe('Smoke Test - Question 1 / 2');
});

test('/exams show reopens the current question, not the first', async ({ player }) => {
    const at = await examBlock(player, 'smoke', 'Smoke Test');
    await answerAndFollow(player, await open(player, at), 'Right');
    const shown = nextDialog(player.bot);
    player.chat('/exams show');
    expect((await shown).title).toBe('Smoke Test - Question 2 / 2');
});

test('clicking the exam block again reopens the current question without starting over', FULL, async ({ player, server }) => {
    const at = await examBlock(player, 'smoke', 'Smoke Test');
    await answerAndFollow(player, await open(player, at), 'Right');
    const again = await open(player, at);
    expect(again.title).toBe('Smoke Test - Question 2 / 2');
    expect(linesNow(server, new RegExp(`PROBE event commence ${player.username} `))).toHaveLength(1);
});

test('a player taking one exam cannot start another', async ({ player }) => {
    const smoke = await examBlock(player, 'smoke', 'Smoke Test');
    const second = await examBlock(player, 'second', 'Second Exam');
    await open(player, smoke);
    await click(player, second);
    await expect(player).toHaveReceivedMessage(message('start.already-taking', { exam: 'Smoke Test' }));
});

test('a press on a question already answered is ignored', FULL, async ({ player, server }) => {
    const at = await examBlock(player, 'smoke', 'Smoke Test');
    const first = await open(player, at);
    const second = await answerAndFollow(player, first, 'Right');
    // The first dialog's buttons are still in hand: press its wrong answer.
    await press(player.bot, first.buttons.find(button => button.label === letterOf(first, 'Wrong A'))!);
    await sleep(500);
    await answerLast(player, second, 'Right');
    // Had the stale press counted, the score would be 50%.
    await expect(player).toHaveReceivedMessage(message('result.score', { score: 100 }));
    await loggedNow(server, `PROBE event conclude ${player.username} smoke PASSED`);
});

test('forged clicks are ignored or answered as a bad letter, and never crash anything', FULL, async ({ player, server }) => {
    const at = await examBlock(player, 'smoke', 'Smoke Test');
    await open(player, at);
    await sleep(200);
    // An answer this question does not have, by index.
    sendClick(player.bot, 'exams:answer/0/9', {});
    await expect(player).toHaveReceivedMessage(message('answer.no-such-answer', { first: 'A', last: 'B' }));
    player.clearMessages();
    // A question the attempt is not on; ids that are not Exams' answers at all.
    for (const id of ['exams:answer/7/0', 'exams:answer/999999999/0', 'exams:answer/9999999999/0', 'exams:answer/0',
        'exams:answer/0/0/0', 'exams:answer/-1/0', 'exams:answer/a/b', 'exams:other', 'minecraft:answer/0/1',
        'otherplugin:answer/0/1']) {
        sendClick(player.bot, id, {});
    }
    await sleep(1000);
    await expect(player).not.toHaveReceivedMessage(/./, { timeout: 200 });
    await notLoggedNow(server, /Exception|Could not pass event/, 200);
    // The attempt is where it was.
    const shown = nextDialog(player.bot);
    player.chat('/exams show');
    expect((await shown).title).toBe('Smoke Test - Question 1 / 2');
    // A forged right answer still counts: the id is all the client ever sends.
    sendClick(player.bot, 'exams:answer/0/1', {});
    const next = await nextDialog(player.bot);
    expect(next.title).toBe('Smoke Test - Question 2 / 2');
});

test('a forged answer click with no exam open says there is none', async ({ player }) => {
    sendClick(player.bot, 'exams:answer/0/0', {});
    await expect(player).toHaveReceivedMessage(message('answer.not-taking-exam'));
});

test('two clicks on an exam block within half a second count once', FULL, async ({ player, server }) => {
    const at = await examBlock(player, 'second', 'Second Exam');
    forgetDialogs(player.bot);
    await click(player, at);
    const { rightClick } = await import('../support/world.js');
    await rightClick(player, at);
    await rightClick(player, at);
    await sleep(1500);
    expect(linesNow(server, new RegExp(`PROBE event commence ${player.username} `))).toHaveLength(1);
    // Exactly one dialog arrived: the one the first click opened.
    await nextDialog(player.bot, 1000);
    const extra = await nextDialog(player.bot, 1000).then(() => true, () => false);
    expect(extra).toBe(false);
});

test('/exams cancel ends the exam, closes the screen and keeps no score', FULL, async ({ player, server }) => {
    const at = await examBlock(player, 'smoke', 'Smoke Test');
    await answerAndFollow(player, await open(player, at), 'Right');
    player.chat('/exams cancel');
    await expect(player).toHaveReceivedMessage(message('cancel.cancelled'));
    await loggedNow(server, `PROBE event conclude ${player.username} smoke CANCELLED score=0.50 passed=false answered=1/2`);
    // A free exam says nothing of refunds, and no score is shown.
    await expect(player).not.toHaveReceivedMessage('refund', { timeout: 500 });
    await expect(player).not.toHaveReceivedMessage('Your score', { timeout: 200 });
    player.chat('/exams show');
    await expect(player).toHaveReceivedMessage(message('answer.not-taking-exam'));
    // A new attempt starts at the first question.
    expect((await open(player, at)).title).toBe('Smoke Test - Question 1 / 2');
});

test('another plugin can stop an exam starting', FULL, async ({ player, server }) => {
    const at = await examBlock(player, 'smoke', 'Smoke Test');
    await probe(server, 'cancel commence on');
    try {
        forgetDialogs(player.bot);
        const shown = nextDialog(player.bot, 2000).then(() => true, () => false);
        await click(player, at);
        await expect(player).toHaveReceivedMessage(message('start.cancelled-by-plugin'));
        expect(await shown).toBe(false);
        player.chat('/exams show');
        await expect(player).toHaveReceivedMessage(message('answer.not-taking-exam'));
    } finally {
        await probe(server, 'cancel commence off');
    }
    expect((await open(player, at)).title).toBe('Smoke Test - Question 1 / 2');
});

test('a question can have 26 answers, A to Z, and one can have just one', async ({ player }) => {
    const at = await examBlock(player, 'alphabet', 'Alphabet');
    const first = await open(player, at);
    expect([...answers(first).keys()].join('')).toBe('ABCDEFGHIJKLMNOPQRSTUVWXYZ');
    expect(letterOf(first, 'Right')).toBe('Z');
    expect(first.buttons).toHaveLength(26);
    const second = await answerAndFollow(player, first, 'Right');
    expect([...answers(second).keys()]).toEqual(['A']);
    player.chat('/exams b');
    await expect(player).toHaveReceivedMessage(message('answer.no-such-answer', { first: 'A', last: 'A' }));
    await answerLast(player, second, 'Right');
    await expect(player).toHaveReceivedMessage(message('result.passed', { exam: 'Alphabet' }));
});

test('exam text is MiniMessage: tags format it, and command syntax shows as written', async ({ player }) => {
    const at = await examBlock(player, 'markup', 'Fancy Exam');
    const first = await open(player, at);
    expect(first.title).toBe('Fancy Exam - Question 1 / 2');
    expect(prompt(first)).toBe('Which command finds an item? Use /find');
    expect([...answers(first).values()]).toEqual(['/find <item>', 'Wrong <prefix> <player>']);
    const second = await answerAndFollow(player, first, '/find <item>');
    // A tag left open is not a tag: the text shows raw.
    expect(prompt(second)).toBe('A broken <gold tag');
    expect([...answers(second).values()]).toEqual(['Wrong <unclosed', 'Right']);
    await answerLast(player, second, 'Right');
    await expect(player).toHaveReceivedMessage(message('result.passed', { exam: 'Fancy Exam' }));
});

test('a 1.x exam file pairs answers with questions by position', async ({ player }) => {
    const at = await examBlock(player, 'legacy', 'Legacy Exam');
    const first = await open(player, at);
    expect(prompt(first)).toBe('Legacy first');
    await answerLast(player, await answerAndFollow(player, first, 'Right'), 'Right');
    await expect(player).toHaveReceivedMessage(message('result.passed', { exam: 'Legacy Exam' }));
});

test('a percent sign on the pass mark is read: 50% passes with one of two', async ({ player }) => {
    const at = await examBlock(player, 'survivor', 'Survivor');
    await answerLast(player, await answerAndFollow(player, await open(player, at), 'Wrong'), 'Right');
    await expect(player).toHaveReceivedMessage(message('result.score', { score: 50 }));
    await expect(player).toHaveReceivedMessage(message('result.passed', { exam: 'Survivor' }));
});

test('leaving mid-exam abandons it at once with no grace time set', FULL, async ({ player, server }) => {
    const at = await examBlock(player, 'smoke', 'Smoke Test');
    await open(player, at);
    await player.rejoin();
    await loggedNow(server, `PROBE event conclude ${player.username} smoke ABANDONED`);
    player.chat('/exams show');
    await expect(player).toHaveReceivedMessage(message('answer.not-taking-exam'));
});
