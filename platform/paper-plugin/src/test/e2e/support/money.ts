import type { PlayerWrapper, ServerWrapper } from '@plugwright/runner';

/** Sets a player's balance through Essentials on the console. */
export async function setBalance(server: ServerWrapper, name: string, amount: number): Promise<void> {
    await server.execute(`eco set ${name} ${amount}`);
}

/** A balance as Essentials reports it to the console, as a number. */
export async function balance(server: ServerWrapper, name: string): Promise<number> {
    const answer = await server.execute(`balance ${name}`);
    const match = /\$([\d,]+(?:\.\d+)?)/.exec(answer);
    if (!match) throw new Error(`no balance for ${name} in ${JSON.stringify(answer)}`);
    return Number(match[1].replace(/,/g, ''));
}

/** Waits for a balance to read as expected: Vault calls finish a moment after the message. */
export async function balanceBecomes(server: ServerWrapper, name: string, expected: number, timeoutMs = 5000): Promise<void> {
    const deadline = Date.now() + timeoutMs;
    let seen = NaN;
    while (Date.now() < deadline) {
        seen = await balance(server, name);
        if (Math.abs(seen - expected) < 0.001) return;
        await new Promise(resolve => setTimeout(resolve, 200));
    }
    throw new Error(`${name} has ${seen}, not ${expected}`);
}

export function nameOf(player: PlayerWrapper): string {
    return player.username!;
}
