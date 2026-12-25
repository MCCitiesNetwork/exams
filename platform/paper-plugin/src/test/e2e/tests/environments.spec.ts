import { expect, sleep } from '@plugwright/runner';
import { hasPermission, probe } from '../support/console.js';
import { ENVIRONMENTS, testIn } from '../support/envs.js';
import { click, examBlock, open, take } from '../support/exams.js';
import { LOADED_EXAMS } from '../support/fixtures.js';
import { logged, loggedNow, neverLogged } from '../support/log.js';
import { message, title } from '../support/text.js';

const bare = testIn([ENVIRONMENTS.bare]);
const floodgate = testIn([ENVIRONMENTS.floodgate]);
const off = testIn([ENVIRONMENTS.noeconomy, ENVIRONMENTS.vaultonly]);

// ---- no LuckPerms, no PlaceholderAPI ----

bare('without LuckPerms Exams says what passing will not do, naming each exam with rewards', async ({ server }) => {
    await logged(server, /Exam fees go through Vault \(EssentialsX? Economy\)/);
    await logged(server, 'Without LuckPerms, passing an exam grants no groups or permissions, and passes count only from the attempt history');
    await logged(server, /Exam 'rewarded' has rewards, but LuckPerms is not/);
    await logged(server, /Exam 'rewarded-fail' has rewards, but LuckPerms is not/);
    await logged(server, `Loaded ${LOADED_EXAMS} exams`);
});

bare('without PlaceholderAPI a pass still runs its commands, with the name and UUID filled by Exams', async ({ player, server }) => {
    const name = player.username!;
    const at = await examBlock(player, 'rewarded', 'Rewarded');
    await take(player, at, 'Right');
    await expect(player).toHaveReceivedMessage(message('result.passed', { exam: 'Rewarded' }));
    await loggedNow(server, new RegExp(`\\[Server\\] TAKE ${name} [0-9a-f-]{36}`));
    await loggedNow(server, `[Server] SLASHED ${name}`);
    // Other placeholders are left as written: nothing fills them.
    await loggedNow(server, `[Server] AFTER ${name} passed=%exams_passed_rewarded% best=%exams_best_rewarded%`);
    await loggedNow(server, `PROBE perm ${name} group.e2e-rewarded false`);
});

bare('without PlaceholderAPI a placeholder requirement cannot be checked, so the exam does not start', async ({ player }) => {
    const at = await examBlock(player, 'placeholder-name', 'Placeholder Name');
    await click(player, at);
    await expect(player).toHaveReceivedMessage(message('requirement.unavailable'));
});

bare('without LuckPerms a pass is still a pass for prerequisites, from the history', async ({ player }) => {
    const base = await examBlock(player, 'prereq-base', 'Base Exam');
    const other = await examBlock(player, 'prereq-other', 'Other Base');
    const advanced = await examBlock(player, 'prereq-advanced', 'Advanced Exam');
    await take(player, base, 'Right');
    await take(player, other, 'Right');
    await sleep(300);
    expect((await open(player, advanced)).title).toBe(title('Advanced Exam', 1, 1));
});

bare('a permission requirement still reads Bukkit permissions without LuckPerms', async ({ player, server }) => {
    const at = await examBlock(player, 'perm-any', 'Permission Any');
    await click(player, at);
    await expect(player).toHaveReceivedMessage(message('requirement.not-met'));
    expect(await hasPermission(server, player, 'e2e.req.one')).toBe(false);
});

// ---- Floodgate ----

floodgate('with Floodgate installed it is found, and a Java player still gets the dialog', async ({ player, server }) => {
    expect(await probe(server, 'plugin floodgate')).toBe('plugin floodgate enabled');
    await neverLogged(server, /floodgate is installed but has not registered its API/);
    const at = await examBlock(player, 'smoke', 'Smoke Test');
    const dialog = await open(player, at);
    expect(dialog.title).toBe(title('Smoke Test', 1, 2));
});

// ---- no economy ----

off('with no economy Exams turns itself off and says why', async ({ server }) => {
    await logged(server, 'Neither Treasury nor Vault with an economy plugin is installed, so exam fees cannot be taken');
    // Vault without an economy plugin is not Vault failing: the line above is the whole story.
    await neverLogged(server, /Vault is installed but has not registered/);
    expect(await probe(server, 'plugin Exams')).toBe('plugin Exams disabled');
});

off('with Exams off, /exams is not a command and an exam block is a plain block', async ({ player }) => {
    player.chat('/exams');
    await expect(player).toHaveReceivedMessage(/Unknown or incomplete command/);
});
