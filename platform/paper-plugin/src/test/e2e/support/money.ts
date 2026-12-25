import { poll } from '@plugwright/runner';
import type { ServerWrapper } from '@plugwright/runner';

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

/** Waits for an amount to read as expected: a payment finishes a moment after its message. */
export async function amountBecomes(read: () => Promise<number>, expected: number, what: string, timeout = 8000): Promise<void> {
    let seen = NaN;
    await poll(async () => {
        seen = await read().catch(() => NaN);
        return Math.abs(seen - expected) < 0.001 || undefined;
    }, { timeout, interval: 200, message: () => `${what} is ${seen}, not ${expected}` });
}

export function balanceBecomes(server: ServerWrapper, name: string, expected: number): Promise<void> {
    return amountBecomes(() => balance(server, name), expected, `the balance of ${name}`);
}
