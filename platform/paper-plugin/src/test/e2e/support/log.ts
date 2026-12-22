import { expect, sleep } from '@plugwright/runner';
import type { PlayerWrapper, ServerWrapper } from '@plugwright/runner';

/** Asserts a line the server logged since it started, at any time before now or within the timeout. */
export async function logged(server: ServerWrapper, line: string | RegExp, timeout = 5000): Promise<void> {
    await expect(server).toHaveReceivedMessage(line, { since: 0, timeout });
}

/** Asserts a line logged since the test began, or since {@code from} in the console log. */
export async function loggedNow(server: ServerWrapper, line: string | RegExp, timeout = 5000, from?: number): Promise<void> {
    await expect(server).toHaveReceivedMessage(line, { timeout, since: from });
}

// The runner's own .not matcher passes on its first look, whatever its timeout: a line that turns up
// a moment later goes unseen. So these wait first and look once, and specs use them, never .not.

/** Asserts the server has logged no such line since it started. */
export async function neverLogged(server: ServerWrapper, line: string | RegExp): Promise<void> {
    await expect(server).not.toHaveReceivedMessage(line, { since: 0, timeout: 0 });
}

/** Asserts no such line was logged since the test began, giving one {@code ms} to turn up. */
export async function notLoggedNow(server: ServerWrapper, line: string | RegExp, ms = 500): Promise<void> {
    await sleep(ms);
    await expect(server).not.toHaveReceivedMessage(line, { timeout: 0 });
}

/** Asserts the player was sent no such message since the last clear, giving one {@code ms} to turn up. */
export async function notReceived(player: PlayerWrapper, text: string | RegExp, ms = 500): Promise<void> {
    await sleep(ms);
    await expect(player).not.toHaveReceivedMessage(text, { timeout: 0 });
}

/** Lines logged since the test began that match. */
export function linesNow(server: ServerWrapper, line: RegExp): string[] {
    return server.session.consoleLog.slice(server.startIndex).filter(text => line.test(text));
}
