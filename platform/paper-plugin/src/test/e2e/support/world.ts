import { poll, sleep } from '@plugwright/runner';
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

/**
 * Teleports the bot and waits until the bot has taken the move. The server's position packet also
 * sets where the bot looks, so a look turned before it arrives is lost.
 */
export async function teleport(player: PlayerWrapper, x: number, y: number, z: number): Promise<void> {
    const moved = new Promise<void>(resolve => player.bot.once('forcedMove', () => resolve()));
    await player.teleport(x, y, z);
    await Promise.race([moved, sleep(3000)]);
}

/**
 * Teleports the bot two blocks west of a block, on the block's level, and waits for the ground there
 * to arrive. A bot already there stays: until it confirms a teleport the server drops what it does,
 * a click it has just sent included.
 */
async function goBefore(player: PlayerWrapper, block: { x: number; y: number; z: number }): Promise<void> {
    const spot = new Vec3(block.x - 1.5, block.y, block.z + 0.5);
    if (player.bot.entity.position.distanceTo(spot) > 0.1) await teleport(player, spot.x, spot.y, spot.z);
    await poll(() => player.bot.blockAt(new Vec3(block.x, block.y - 1, block.z)) ?? undefined,
        { message: `the chunk at ${block.x} ${block.z} did not arrive` });
}

/** Stands the bot two blocks west of a block, with the block under its cursor. */
export async function standBefore(player: PlayerWrapper, block: { x: number; y: number; z: number }): Promise<void> {
    await goBefore(player, block);
    // Until the bot itself sees the block under its cursor, it is still turning or still arriving.
    await poll(async () => {
        await player.bot.lookAt(new Vec3(block.x + 0.5, block.y + 0.5, block.z + 0.5), true);
        const cursor = player.bot.blockAtCursor(5)?.position;
        return (cursor && cursor.x === block.x && cursor.y === block.y && cursor.z === block.z) || undefined;
    }, { message: `the block at ${block.x} ${block.y} ${block.z} is not under the bot's cursor` });
    // The bot sends where it looks on its next physics tick; a command before that aims at nothing.
    await player.bot.waitForTicks(2);
}

/** Waits until the bot sees this block as {@code name}, such as {@code stone} or {@code air}. */
export async function blockIs(player: PlayerWrapper, at: { x: number; y: number; z: number }, name: string): Promise<void> {
    const seen = () => player.bot.blockAt(new Vec3(at.x, at.y, at.z))?.name;
    await poll(() => seen() === name || undefined, { message: () => `the block at ${at.x} ${at.y} ${at.z} is ${seen()}, not ${name}` });
}

/** Right-clicks a block with the main hand, as a player does. */
export async function rightClick(player: PlayerWrapper, at: { x: number; y: number; z: number }): Promise<void> {
    const block = player.bot.blockAt(new Vec3(at.x, at.y, at.z));
    if (!block) throw new Error(`the bot cannot see the block at ${at.x} ${at.y} ${at.z}`);
    await player.bot.activateBlock(block);
}

/** Uses what is in the off hand on a block's top, as the client does when the main hand did nothing. */
export async function rightClickOffHand(player: PlayerWrapper, at: { x: number; y: number; z: number }): Promise<void> {
    const bot = player.bot as PlayerWrapper['bot'] & { _nextSequence(): number };
    await bot.lookAt(new Vec3(at.x + 0.5, at.y + 1, at.z + 0.5), true);
    await bot.waitForTicks(2);
    bot._client.write('block_place', {
        location: new Vec3(at.x, at.y, at.z), direction: 1, hand: 1, cursorX: 0.5, cursorY: 1, cursorZ: 0.5,
        insideBlock: false, sequence: bot._nextSequence(), worldBorderHit: false,
    });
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
    await goBefore(player, at);
    player.chat(`/setblock ${at.x} ${at.y} ${at.z} minecraft:stone`);
    await blockIs(player, at, 'stone');
    await standBefore(player, at);
}
