import { expect } from '@plugwright/runner';
import type { PlayerWrapper } from '@plugwright/runner';
import type { Dialog } from '../lib/dialogs.js';
import { forgetDialogs, nextDialog, press, pressAndFollow } from '../lib/dialogs.js';
import { message } from './text.js';
import { lot, placeStone, rightClick, sleep, standBefore } from './world.js';

export interface Position {
    x: number;
    y: number;
    z: number;
}

/**
 * Watches every bot this session creates for dialogs from its first packet. A bot made by
 * {@code rejoin} is otherwise watched only once a spec asks about it, after the dialog Exams shows
 * on join has gone by.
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
    const last = lastClick.get(player.bot) ?? 0;
    const wait = last + CLICK_WINDOW_MS - Date.now();
    if (wait > 0) await sleep(wait);
    await standBefore(player, at);
    lastClick.set(player.bot, Date.now());
    await rightClick(player, at);
}

/** Right-clicks an exam block and returns the question dialog it opens. */
export async function open(player: PlayerWrapper, at: Position): Promise<Dialog> {
    forgetDialogs(player.bot);
    const shown = nextDialog(player.bot, 8000);
    shown.catch(() => undefined);
    await click(player, at);
    return shown;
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
    return pressAndFollow(player.bot, dialog, letterOf(dialog, text));
}

/** Presses the answer with this text when no question follows it. */
export async function answerLast(player: PlayerWrapper, dialog: Dialog, text: string): Promise<void> {
    const letter = letterOf(dialog, text);
    const button = dialog.buttons.find(b => b.label === letter);
    if (!button) throw new Error(`no button ${letter}`);
    await press(player.bot, button);
}

/**
 * Answers every question of an attempt from its dialogs, by each question's text. {@code pick}
 * chooses the answer to press, as text; the last press is followed by no dialog.
 */
export async function answerAll(player: PlayerWrapper, first: Dialog, pick: (question: string, offered: string[]) => string,
                                count: number): Promise<void> {
    let dialog = first;
    for (let i = 0; i < count; i++) {
        const choice = pick(prompt(dialog), [...answers(dialog).values()]);
        if (i === count - 1) {
            await answerLast(player, dialog, choice);
        } else {
            dialog = await answerAndFollow(player, dialog, choice);
        }
    }
}
