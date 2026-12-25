import { expect, sleep } from '@plugwright/runner';
import type { PlayerWrapper, ServerWrapper } from '@plugwright/runner';
import type { Dialog } from '../lib/dialogs.js';
import { buttonOf, dialogAfter, forgetDialogs, nextDialog, press } from '../lib/dialogs.js';
import { withCancelled } from './console.js';
import { loggedNow } from './log.js';
import { message } from './text.js';
import { lot, placeStone, rightClick, standBefore } from './world.js';

export interface Position {
    x: number;
    y: number;
    z: number;
}

/**
 * Watches every bot this session creates for dialogs from its first packet. A bot made by
 * {@code rejoin} is otherwise watched only once a spec asks about it, after the dialog Exams shows
 * on join has gone by. {@code testIn} calls this for every test.
 */
export function watchDialogsFromJoin(player: PlayerWrapper): void {
    const session = player.session as unknown as { createBot: (options: unknown) => PlayerWrapper['bot']; watched?: boolean };
    if (session.watched) return;
    const create = session.createBot.bind(session);
    session.createBot = options => {
        const bot = create(options);
        forgetDialogs(bot);
        return bot;
    };
    session.watched = true;
}

/** Exams lets one click per player through every 500 ms; a spec waits out the window between its own. */
const CLICK_WINDOW_MS = 600;
const lastClick = new WeakMap<object, number>();
/** From when to wait the window out: the last click, or the dialog that showed the server had handled it. */
const windowFrom = new WeakMap<object, number>();

/** Places a stone on a fresh lot and makes it start {@code examId}, as an operator does. */
export async function examBlock(player: PlayerWrapper, examId: string, examName: string): Promise<Position> {
    const at = lot();
    await player.makeOp();
    await placeStone(player, at);
    player.chat(`/exams create ${examId}`);
    await expect(player).toHaveReceivedMessage(message('block.created', { exam: examName }));
    await player.deOp();
    return at;
}

/** Right-clicks an exam block, after the click window of the last one has passed. */
export async function click(player: PlayerWrapper, at: Position): Promise<void> {
    await standBefore(player, at);
    const wait = (windowFrom.get(player.bot) ?? 0) + CLICK_WINDOW_MS - Date.now();
    if (wait > 0) await sleep(wait);
    lastClick.set(player.bot, Date.now());
    windowFrom.set(player.bot, Date.now());
    await rightClick(player, at);
}

/**
 * Right-clicks an exam block and returns the question dialog it opens. The bot goes there first, so the
 * time allowed is the server's alone: forty bots wait many seconds for their teleports. The click window
 * starts again at the dialog, as a slow tick can bring two clicks sent 600 ms apart within 500 ms of each other.
 */
export async function open(player: PlayerWrapper, at: Position): Promise<Dialog> {
    await standBefore(player, at);
    const dialog = await dialogAfter(player.bot, () => click(player, at), 8000);
    windowFrom.set(player.bot, Date.now());
    return dialog;
}

/** How long ago the bot last clicked: after {@link open}, how long the server took to show the dialog. */
export function sinceClick(player: PlayerWrapper): number {
    return Date.now() - lastClick.get(player.bot)!;
}

/** Whether the bot is shown a dialog within {@code ms}. */
export function dialogShown(player: PlayerWrapper, ms: number): Promise<boolean> {
    return nextDialog(player.bot, ms).then(() => true, () => false);
}

/** Right-clicks a block and asserts that no question opens. */
export async function opensNothing(player: PlayerWrapper, at: Position): Promise<void> {
    forgetDialogs(player.bot);
    await click(player, at);
    expect(await dialogShown(player, 1500)).toBe(false);
}

/** Clicks an exam block while another plugin kicks whoever starts an exam, and asserts that the attempt ended with them. */
export async function kickedAsItStarts(player: PlayerWrapper, server: ServerWrapper, at: Position, examId: string): Promise<void> {
    await withCancelled(server, 'commence-kick', async () => {
        await click(player, at);
        await loggedNow(server, `PROBE event conclude ${player.username} ${examId} ABANDONED`);
    });
    await player.rejoin();
    player.chat('/exams show');
    await expect(player).toHaveReceivedMessage(message('answer.not-taking-exam'));
}

/** Opens the exam and answers its questions in turn, by each answer's text; the last ends the attempt. */
export async function take(player: PlayerWrapper, at: Position, ...picks: string[]): Promise<void> {
    let dialog = await open(player, at);
    for (const pick of picks.slice(0, -1)) dialog = await answerAndFollow(player, dialog, pick);
    await answerLast(player, dialog, picks.at(-1)!);
}

/** Joins again, as a new bot, and returns the question Exams shows on the join. */
export async function rejoinToQuestion(player: PlayerWrapper): Promise<Dialog> {
    await player.rejoin();
    return nextDialog(player.bot, 10_000);
}

/** The text of the dialog's body, every line. */
export function lines(dialog: Dialog): string[] {
    return dialog.body.join('\n').split('\n');
}

/** The answers the dialog lists, by letter, in the order shown. */
export function answers(dialog: Dialog): Map<string, string> {
    const listed = new Map<string, string>();
    for (const line of lines(dialog)) {
        const match = /^([A-Z]) » (.*)$/.exec(line);
        if (match) listed.set(match[1], match[2]);
    }
    return listed;
}

/** The letter the dialog shows {@code text} under. Answers may be shuffled, so never by position. */
export function letterOf(dialog: Dialog, text: string): string {
    for (const [letter, answer] of answers(dialog)) {
        if (answer === text) return letter;
    }
    throw new Error(`"${dialog.title}" has no answer "${text}". It lists: ${[...answers(dialog).values()].join(' | ')}`);
}

/** The question the dialog asks: its first line. */
export function prompt(dialog: Dialog): string {
    return lines(dialog)[0];
}

/** Presses the answer with this text and returns the next question. */
export function answerAndFollow(player: PlayerWrapper, dialog: Dialog, text: string): Promise<Dialog> {
    return dialogAfter(player.bot, () => answerLast(player, dialog, text));
}

/** Presses the answer with this text when no question follows it. */
export async function answerLast(player: PlayerWrapper, dialog: Dialog, text: string): Promise<void> {
    await press(player.bot, buttonOf(dialog, letterOf(dialog, text)));
}
