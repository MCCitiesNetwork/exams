import { expect } from '@plugwright/runner';
import { ENVIRONMENTS, testIn } from '../support/envs.js';
import { message } from '../support/text.js';
import { answerLast, examBlock, open } from '../support/exams.js';
import { hasPermission, permissionBecomes } from '../support/console.js';
import { loggedNow, notLoggedNow } from '../support/log.js';
import { sleep } from '../support/world.js';

const test = testIn([ENVIRONMENTS.vault]);

const FULL = { requires: { consoleOutput: 'full' as const } };

/** Groups and a track for the rewards fixture; making them twice is harmless. */
async function luckPermsSetup(server: Parameters<typeof hasPermission>[0]): Promise<void> {
    for (const group of ['e2e-rewarded', 'e2e-old', 'e2e-track-a', 'e2e-track-b', 'e2e-never']) {
        await server.execute(`lp creategroup ${group}`);
    }
    await server.execute('lp createtrack e2e-track');
    await server.execute('lp track e2e-track append e2e-track-a');
    await server.execute('lp track e2e-track append e2e-track-b');
}

test('a pass grants groups and permissions, removes groups, clears a track, then runs the pass commands',
    FULL, async ({ player, server }) => {
        await luckPermsSetup(server);
        const name = player.username!;
        await server.execute(`lp user ${name} parent add e2e-old`);
        await server.execute(`lp user ${name} parent add e2e-track-a`);
        await permissionBecomes(server, player, 'group.e2e-track-a', true);
        const at = await examBlock(player, 'rewarded', 'Rewarded');
        const dialog = await open(player, at);
        // The take command ran with the player's name and UUID filled in.
        await loggedNow(server, new RegExp(`\\[Server\\] TAKE ${name} [0-9a-f-]{36}`));
        await answerLast(player, dialog, 'Right');
        await expect(player).toHaveReceivedMessage(message('result.passed', { exam: 'Rewarded' }));

        await permissionBecomes(server, player, 'group.e2e-rewarded', true);
        await permissionBecomes(server, player, 'e2e.reward.node', true);
        await permissionBecomes(server, player, 'group.e2e-old', false);
        await permissionBecomes(server, player, 'group.e2e-track-a', false);
        // The first pass command ran after the groups were granted, so it saw the new one.
        await loggedNow(server, `PROBE perm ${name} group.e2e-rewarded true`);
        // A leading slash is dropped; a command no plugin has is warned about and the rest still run.
        await loggedNow(server, `[Server] SLASHED ${name}`);
        await loggedNow(server, /No command answered an exam command: e2enosuchcommand|Unknown command/);
        await loggedNow(server, `[Server] AFTER ${name} passed=true best=100`);
        await loggedNow(server, "LuckPerms has no group called 'e2e-missing-group'");
        await loggedNow(server, "LuckPerms has no track called 'e2e-no-such-track' to clear");
    });

test('a failed attempt grants nothing and runs no pass commands', FULL, async ({ player, server }) => {
    await luckPermsSetup(server);
    const at = await examBlock(player, 'rewarded-fail', 'Rewarded Fail');
    await answerLast(player, await open(player, at), 'Wrong');
    await expect(player).toHaveReceivedMessage(message('result.failed', { exam: 'Rewarded Fail' }));
    await sleep(1000);
    expect(await hasPermission(server, player, 'group.e2e-never')).toBe(false);
    await notLoggedNow(server, `NEVER ${player.username}`);
    // A take_cmds of [""] runs nothing: no blank command reached the console.
    await notLoggedNow(server, /Unknown or incomplete command|No command answered an exam command: $/, 200);
});

test('rewards from a pass outlive a rejoin: LuckPerms saved them', async ({ player, server }) => {
    await luckPermsSetup(server);
    const at = await examBlock(player, 'rewarded', 'Rewarded');
    await answerLast(player, await open(player, at), 'Right');
    await permissionBecomes(server, player, 'group.e2e-rewarded', true);
    await player.rejoin();
    await sleep(1000);
    expect(await hasPermission(server, player, 'group.e2e-rewarded')).toBe(true);
    expect(await hasPermission(server, player, 'e2e.reward.node')).toBe(true);
});
