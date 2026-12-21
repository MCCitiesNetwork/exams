import { test as base } from '@plugwright/runner';

type Body = Parameters<typeof base>[2] & {};
type Options = Exclude<Parameters<typeof base>[1], Body | undefined>;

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
 * {@code const test = testIn([ENVIRONMENTS.vault])}.
 */
export function testIn(environments: string[]): typeof base {
    const wrapped = ((name: string, optionsOrBody: Options | Body, maybeBody?: Body) => {
        if (typeof optionsOrBody === 'function') {
            return base(name, { environments }, optionsOrBody);
        }
        return base(name, { ...optionsOrBody, environments }, maybeBody!);
    }) as typeof base;
    return Object.assign(wrapped, base);
}
