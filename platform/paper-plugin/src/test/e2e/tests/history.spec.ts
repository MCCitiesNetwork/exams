import { expect } from '@plugwright/runner';
import { ENVIRONMENTS, testIn } from '../support/envs.js';
import { historyRow, message } from '../support/text.js';
import { answerAndFollow, answerLast, examBlock, open } from '../support/exams.js';
import { sleep } from '../support/world.js';

const test = testIn([ENVIRONMENTS.vault]);

const ROW = /^- (.+) (\d{4}-\d{2}-\d{2} \d{2}:\d{2}) (passed|failed|timed out|cancelled|abandoned) (\d+)%$/;

function rows(lines: string[]): RegExpExecArray[] {
    return lines.map(line => ROW.exec(line)).filter((match): match is RegExpExecArray => match !== null);
}

test('a player with no attempts is told so', async ({ player }) => {
    player.chat('/exams history');
    await expect(player).toHaveReceivedMessage(message('history.empty', { player: player.username! }));
});

test('history lists attempts newest first with their outcome and score', async ({ player }) => {
    const smoke = await examBlock(player, 'smoke', 'Smoke Test');
    await answerLast(player, await answerAndFollow(player, await open(player, smoke), 'Right'), 'Right');
    await expect(player).toHaveReceivedMessage(message('result.passed', { exam: 'Smoke Test' }));
    await answerLast(player, await answerAndFollow(player, await open(player, smoke), 'Wrong A'), 'Right');
    await expect(player).toHaveReceivedMessage(message('result.failed', { exam: 'Smoke Test' }));
    await answerAndFollow(player, await open(player, smoke), 'Right');
    player.chat('/exams cancel');
    await expect(player).toHaveReceivedMessage(message('cancel.cancelled'));
    await sleep(500);
    player.clearMessages();
    player.chat('/exams history');
    await expect(player).toHaveReceivedMessage(message('history.header', { player: player.username! }));
    await sleep(500);
    const shown = rows(player.messageBuffer.slice());
    expect(shown.map(row => [row[1], row[3], row[4]])).toEqual([
        ['Smoke Test', 'cancelled', '50'],
        ['Smoke Test', 'failed', '50'],
        ['Smoke Test', 'passed', '100'],
    ]);
    await expect(player).toHaveReceivedMessage(historyRow('Smoke Test', 'cancelled', 50));
    await expect(player).toHaveReceivedMessage(historyRow('Smoke Test', 'failed', 50));
    await expect(player).toHaveReceivedMessage(historyRow('Smoke Test', 'passed', 100));
});

test('history shows the last ten attempts only', async ({ player }) => {
    const at = await examBlock(player, 'anything-goes', 'Anything Goes');
    for (let i = 0; i < 11; i++) {
        await answerLast(player, await open(player, at), i === 0 ? 'Wrong' : 'Right');
        await expect(player).toHaveReceivedMessage(message('result.passed', { exam: 'Anything Goes' }));
        player.clearMessages();
    }
    await sleep(500);
    player.chat('/exams history');
    await expect(player).toHaveReceivedMessage(message('history.header', { player: player.username! }));
    await sleep(500);
    const shown = rows(player.messageBuffer.slice());
    expect(shown).toHaveLength(10);
    // The oldest, the only one scored 0, is the one left out.
    expect(shown.every(row => row[4] === '100')).toBe(true);
});

test('an operator can read another player\'s history; an unknown name is said to be unknown', async ({ player, createPlayer }) => {
    const other = await createPlayer();
    const at = await examBlock(other, 'anything-goes', 'Anything Goes');
    await answerLast(other, await open(other, at), 'Right');
    await expect(other).toHaveReceivedMessage(message('result.passed', { exam: 'Anything Goes' }));
    await sleep(500);
    await player.makeOp();
    player.chat(`/exams history ${other.username}`);
    await expect(player).toHaveReceivedMessage(message('history.header', { player: other.username! }));
    await expect(player).toHaveReceivedMessage(historyRow('Anything Goes', 'passed', 100));
    player.chat('/exams history nobody_ever_here');
    await expect(player).toHaveReceivedMessage(message('history.unknown-player', { player: 'nobody_ever_here' }));
});

test('an operator can read the history of a player who has left', async ({ player, createPlayer }) => {
    const other = await createPlayer();
    const name = other.username!;
    const at = await examBlock(other, 'anything-goes', 'Anything Goes');
    await answerLast(other, await open(other, at), 'Right');
    await expect(other).toHaveReceivedMessage(message('result.passed', { exam: 'Anything Goes' }));
    await sleep(500);
    other.bot.quit();
    await sleep(1000);
    await player.makeOp();
    player.chat(`/exams history ${name}`);
    await expect(player).toHaveReceivedMessage(message('history.header', { player: name }));
    await expect(player).toHaveReceivedMessage(historyRow('Anything Goes', 'passed', 100));
});

test('an attempt at an exam since removed shows its id', async ({ player, server, env }) => {
    const fs = await import('node:fs');
    const path = await import('node:path');
    const { examsFolder } = await import('../support/paths.js');
    const at = await examBlock(player, 'survivor', 'Survivor');
    await answerLast(player, await answerAndFollow(player, await open(player, at), 'Right'), 'Right');
    await expect(player).toHaveReceivedMessage(message('result.passed', { exam: 'Survivor' }));
    const file = path.join(examsFolder(env), 'exams', 'zz-broken.yml');
    const original = fs.readFileSync(file, 'utf8');
    fs.writeFileSync(file, original.replace(/^survivor:/m, 'survivor-renamed:'));
    try {
        await server.execute('exams reload');
        player.clearMessages();
        player.chat('/exams history');
        await expect(player).toHaveReceivedMessage(historyRow('survivor', 'passed', 100));
    } finally {
        fs.writeFileSync(file, original);
        await server.execute('exams reload');
    }
});
