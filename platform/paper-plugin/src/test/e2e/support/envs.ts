import { test as base } from '@plugwright/runner';
import type { TestOptions } from '@plugwright/runner';
import { watchDialogsFromJoin } from './exams.js';

type Body = Parameters<typeof base>[2] & {};

/** The Gradle environments, by the plugins their server has. See build.gradle.kts. */
export const ENVIRONMENTS = {
    /** Vault through EssentialsX, LuckPerms, PlaceholderAPI. */
    vault: 'vault',
    /** Vault through EssentialsX only. */
    bare: 'bare',
    /** Vault through EssentialsX and Floodgate. */
    floodgate: 'floodgate',
    /** Treasury, with Vault, LuckPerms and PlaceholderAPI. */
    treasury: 'treasury',
    /** No economy plugin. */
    noeconomy: 'noeconomy',
    /** Vault with no economy plugin behind it. */
    vaultonly: 'vaultonly',
} as const;

/** Every server on which Exams runs: those with an economy. */
export const RUNNING = [ENVIRONMENTS.vault, ENVIRONMENTS.bare, ENVIRONMENTS.floodgate, ENVIRONMENTS.treasury];

/**
 * {@code test}, run only on these environments. A spec file declares where it applies once:
 * {@code const test = testIn([ENVIRONMENTS.vault])}. Every test may read the server's whole log,
 * and every bot is watched for dialogs from its first packet, so one shown on join is not missed.
 */
export function testIn(environments: string[]): typeof base {
    const wrapped = ((name: string, optionsOrBody: TestOptions | Body, maybeBody?: Body) => {
        const [options, body] = typeof optionsOrBody === 'function' ? [{}, optionsOrBody] : [optionsOrBody, maybeBody!];
        return base(name, { ...options, environments, requires: { consoleOutput: 'full', ...options.requires } }, context => {
            watchDialogsFromJoin(context.player);
            return body(context);
        });
    }) as typeof base;
    return Object.assign(wrapped, base);
}
