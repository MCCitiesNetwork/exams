import { expect } from '@plugwright/runner';
import type { ServerWrapper } from '@plugwright/runner';

/** Asserts a line the server logged since it started, at any time before now or within the timeout. */
export async function logged(server: ServerWrapper, line: string | RegExp, timeout = 5000): Promise<void> {
    await expect(server).toHaveReceivedMessage(line, { since: 0, timeout });
}

/** Asserts a line logged since the test began. */
export async function loggedNow(server: ServerWrapper, line: string | RegExp, timeout = 5000): Promise<void> {
    await expect(server).toHaveReceivedMessage(line, { timeout });
}

/** Asserts no such line was logged since the test began, waiting {@code timeout} for one to turn up. */
export async function notLoggedNow(server: ServerWrapper, line: string | RegExp, timeout = 1500): Promise<void> {
    await expect(server).not.toHaveReceivedMessage(line, { timeout });
}

/** Lines logged since the test began that match. */
export function linesNow(server: ServerWrapper, line: RegExp): string[] {
    return server.session.consoleLog.slice(server.startIndex).filter(text => line.test(text));
}

/** Escapes text for a RegExp. */
export function literal(text: string): string {
    return text.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
}
