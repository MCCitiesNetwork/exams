import { poll } from '@plugwright/runner';
import type { PlayerWrapper, ServerWrapper } from '@plugwright/runner';
import { loggedNow } from './log.js';
import { consoleText } from './text.js';

/** Runs a probe command on the console and returns its one answer, without the "PROBE " in front. */
export async function probe(server: ServerWrapper, command: string): Promise<string> {
    const answer = (await server.execute(`examsprobe ${command}`)).trim();
    const line = answer.split('\n').map(text => text.trim()).find(text => text.startsWith('PROBE '));
    if (!line) throw new Error(`the probe did not answer "examsprobe ${command}": ${JSON.stringify(answer)}`);
    return line.substring('PROBE '.length);
}

/** Runs {@code body} while the probe cancels one of Exams' events, or clicks on or breaks of blocks, as another plugin might. */
export async function withCancelled(server: ServerWrapper, event: 'create' | 'remove' | 'commence' | 'commence-kick' | 'click' | 'break',
                                    body: () => Promise<void>): Promise<void> {
    await probe(server, `cancel ${event} on`);
    try {
        await body();
    } finally {
        await probe(server, `cancel ${event} off`);
    }
}

/**
 * Runs {@code body} while the probe holds an exclusive lock on exams.db from outside Exams, and
 * releases it however the body ends. SQLite refuses each of Exams' reads and writes once its 3
 * second busy timeout runs out, one after another: they share one thread.
 */
export async function withLockedDatabase(server: ServerWrapper, body: () => Promise<void>): Promise<void> {
    await withLock(server, 'lockdb', 60, 'unlockdb', body);
}

/**
 * Runs {@code body} while the probe holds every balance in Treasury's database, so that a payment
 * waits, and releases them however the body ends.
 */
export async function withHeldPayments(server: ServerWrapper, body: () => Promise<void>): Promise<void> {
    await withLock(server, 'lockpayments', 40, 'unlockpayments', body);
}

/** @param limit in seconds, should this process die before it unlocks */
async function withLock(server: ServerWrapper, lock: string, limit: number, unlock: string, body: () => Promise<void>): Promise<void> {
    const from = server.session.consoleLog.length;
    await probe(server, `${lock} ${limit}`);
    await loggedNow(server, `PROBE ${lock} held`, 5000, from);
    try {
        await body();
    } finally {
        await probe(server, unlock);
        await loggedNow(server, `PROBE ${lock} released`, 5000, from);
    }
}

/** Whether a player has a permission, as Bukkit sees it: LuckPerms' groups and nodes included. */
export async function hasPermission(server: ServerWrapper, player: PlayerWrapper, node: string): Promise<boolean> {
    const answer = await probe(server, `perm ${player.username} ${node}`);
    if (answer === `perm ${player.username} ${node} true`) return true;
    if (answer === `perm ${player.username} ${node} false`) return false;
    throw new Error(`unexpected probe answer: ${answer}`);
}

/** Waits until a permission reads as expected: LuckPerms applies a change a moment later. */
export async function permissionBecomes(server: ServerWrapper, player: PlayerWrapper, node: string, expected: boolean): Promise<void> {
    await poll(async () => await hasPermission(server, player, node) === expected || undefined,
        { interval: 100, message: `${player.username} ${expected ? 'lacks' : 'still has'} ${node}` });
}

/** Gives a player a permission through LuckPerms, and waits until Bukkit sees it. */
export async function grantPermission(server: ServerWrapper, player: PlayerWrapper, node: string): Promise<void> {
    await server.execute(`lp user ${player.username} permission set ${node} true`);
    await permissionBecomes(server, player, node, true);
}

/** What PlaceholderAPI fills a text with for a player, from the console. */
export async function papi(server: ServerWrapper, name: string, text: string): Promise<string> {
    return consoleText(await server.execute(`papi parse ${name} ${text}`));
}

/** The main world's UUID, as 1.x wrote it in its files. */
export async function worldId(server: ServerWrapper): Promise<string> {
    return (await probe(server, 'world')).split(' ')[1];
}

/** The block at a position as the server has it, such as STONE or AIR. */
export async function serverBlock(server: ServerWrapper, at: { x: number; y: number; z: number }): Promise<string> {
    const answer = await probe(server, `block ${at.x} ${at.y} ${at.z}`);
    return answer.substring(answer.lastIndexOf(' ') + 1);
}
