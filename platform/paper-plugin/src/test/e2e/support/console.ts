import type { PlayerWrapper, ServerWrapper } from '@plugwright/runner';

/** Runs a probe command on the console and returns its one answer, without the "PROBE " in front. */
export async function probe(server: ServerWrapper, command: string): Promise<string> {
    const answer = (await server.execute(`examsprobe ${command}`)).trim();
    const line = answer.split('\n').map(text => text.trim()).find(text => text.startsWith('PROBE '));
    if (!line) throw new Error(`the probe did not answer "examsprobe ${command}": ${JSON.stringify(answer)}`);
    return line.substring('PROBE '.length);
}

/** Whether a player has a permission, as Bukkit sees it: LuckPerms' groups and nodes included. */
export async function hasPermission(server: ServerWrapper, player: PlayerWrapper, node: string): Promise<boolean> {
    const answer = await probe(server, `perm ${player.username} ${node}`);
    if (answer === `perm ${player.username} ${node} true`) return true;
    if (answer === `perm ${player.username} ${node} false`) return false;
    throw new Error(`unexpected probe answer: ${answer}`);
}

/** Waits until a permission reads as expected: LuckPerms applies a change a moment later. */
export async function permissionBecomes(server: ServerWrapper, player: PlayerWrapper, node: string, expected: boolean,
                                        timeoutMs = 5000): Promise<void> {
    const deadline = Date.now() + timeoutMs;
    for (;;) {
        if (await hasPermission(server, player, node) === expected) return;
        if (Date.now() > deadline) throw new Error(`${player.username} ${expected ? 'lacks' : 'still has'} ${node}`);
        await new Promise(resolve => setTimeout(resolve, 200));
    }
}

/** A LuckPerms command on the console. */
export async function luckPerms(server: ServerWrapper, command: string): Promise<string> {
    return server.execute(`lp ${command}`);
}

/** The block at a position as the server has it, such as STONE or AIR. */
export async function serverBlock(server: ServerWrapper, at: { x: number; y: number; z: number }): Promise<string> {
    const answer = await probe(server, `block ${at.x} ${at.y} ${at.z}`);
    return answer.substring(answer.lastIndexOf(' ') + 1);
}
