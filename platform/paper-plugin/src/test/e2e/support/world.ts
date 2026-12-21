import type { PlayerWrapper } from '@plugwright/runner';
import { Vec3 } from 'vec3';

/** The flat world's surface: the first air block above the grass. */
export const GROUND = -60;

let nextLot = 0;

/**
 * A lot of the flat world no other test in this run uses: 16 blocks apart along x, so a block one
 * test leaves behind is never under another test's feet. Every coordinate is whole.
 */
export function lot(): { x: number; y: number; z: number } {
    nextLot += 1;
    return { x: nextLot * 16, y: GROUND, z: 0 };
}

export async function sleep(ms: number): Promise<void> {
    await new Promise(resolve => setTimeout(resolve, ms));
}

/**
 * Teleports the bot and waits until the bot has taken the move. The server's position packet also
 * sets where the bot looks, so a look turned before it arrives is lost.
 */
export async function teleport(player: PlayerWrapper, x: number, y: number, z: number): Promise<void> {
    const moved = new Promise<void>(resolve => player.bot.once('forcedMove', () => resolve()));
    await player.teleport(x, y, z);
    await Promise.race([moved, sleep(3000)]);
}

/** Stands the bot two blocks west of a block, facing it, and waits for the chunk to arrive. */
export async function standBefore(player: PlayerWrapper, block: { x: number; y: number; z: number }): Promise<void> {
    await teleport(player, block.x - 1.5, block.y, block.z + 0.5);
    const deadline = Date.now() + 5000;
    while (!player.bot.blockAt(new Vec3(block.x, block.y - 1, block.z)) && Date.now() < deadline) {
        await sleep(50);
    }
    await player.bot.lookAt(new Vec3(block.x + 0.5, block.y + 0.5, block.z + 0.5), true);
    // Until the bot itself sees the block under its cursor, it is still turning or still arriving.
    while (Date.now() < deadline) {
        const cursor = player.bot.blockAtCursor(5)?.position;
        if (cursor && cursor.x === block.x && cursor.y === block.y && cursor.z === block.z) break;
        await sleep(50);
        await player.bot.lookAt(new Vec3(block.x + 0.5, block.y + 0.5, block.z + 0.5), true);
    }
    // The bot sends where it looks on its next physics tick; a command before that aims at nothing.
    await sleep(250);
}

/** Waits until the bot sees this block as {@code name}, such as {@code stone} or {@code air}. */
export async function blockIs(player: PlayerWrapper, at: { x: number; y: number; z: number }, name: string,
                              timeoutMs = 5000): Promise<void> {
    const deadline = Date.now() + timeoutMs;
    for (;;) {
        const seen = player.bot.blockAt(new Vec3(at.x, at.y, at.z))?.name;
        if (seen === name) return;
        if (Date.now() > deadline) throw new Error(`the block at ${at.x} ${at.y} ${at.z} is ${seen}, not ${name}`);
        await sleep(50);
    }
}

/** Right-clicks a block with the main hand, as a player does. */
export async function rightClick(player: PlayerWrapper, at: { x: number; y: number; z: number }): Promise<void> {
    const block = player.bot.blockAt(new Vec3(at.x, at.y, at.z));
    if (!block) throw new Error(`the bot cannot see the block at ${at.x} ${at.y} ${at.z}`);
    await player.bot.activateBlock(block);
}

/** Breaks a block as the player, in whatever game mode they are in; a refused break is not an error. */
export async function dig(player: PlayerWrapper, at: { x: number; y: number; z: number }): Promise<void> {
    const block = player.bot.blockAt(new Vec3(at.x, at.y, at.z));
    if (!block) throw new Error(`the bot cannot see the block at ${at.x} ${at.y} ${at.z}`);
    await player.bot.dig(block, true).catch(() => undefined);
}

/**
 * Puts a stone at a lot, as an operator, and stands before it. The bot goes there first: a
 * /setblock in a chunk nobody has loaded fails, and the bot would then aim past the block.
 */
export async function placeStone(player: PlayerWrapper, at: { x: number; y: number; z: number }): Promise<void> {
    await teleport(player, at.x - 1.5, GROUND, at.z + 0.5);
    const deadline = Date.now() + 5000;
    while (!player.bot.blockAt(new Vec3(at.x, GROUND - 1, at.z)) && Date.now() < deadline) {
        await sleep(50);
    }
    player.chat(`/setblock ${at.x} ${at.y} ${at.z} minecraft:stone`);
    await blockIs(player, at, 'stone');
    await standBefore(player, at);
}
