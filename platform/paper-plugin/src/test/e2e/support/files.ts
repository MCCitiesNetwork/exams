import fs from 'node:fs';
import path from 'node:path';
import { sleep } from '@plugwright/runner';
import type { Environment, ServerWrapper } from '@plugwright/runner';

type Rewrite = (original: string | null) => string | null;

/** A file in Exams' data folder on the test's server. */
export function examsFile(env: Environment, ...parts: string[]): string {
    const directory = env.directory?.();
    if (!directory) throw new Error('this environment has no server folder on this machine');
    return path.join(directory, 'plugins', 'Exams', ...parts);
}

/**
 * Rewrites a file for the length of {@code body}, and puts it back however {@code body} ends. With
 * {@code rewrite} returning null the file is deleted for that time.
 */
export async function withFile<T>(file: string, rewrite: Rewrite, body: () => Promise<T>): Promise<T> {
    const original = fs.existsSync(file) ? fs.readFileSync(file, 'utf8') : null;
    const changed = rewrite(original);
    if (changed === original) throw new Error(`the rewrite changed nothing in ${file}`);
    if (changed === null) fs.rmSync(file, { force: true });
    else fs.writeFileSync(file, changed);
    try {
        return await body();
    } finally {
        if (original === null) fs.rmSync(file, { force: true });
        else fs.writeFileSync(file, original);
    }
}

/**
 * Reloads Exams from the console. The reload runs on Exams' IO thread and its reply never reaches
 * RCON, so there is nothing to wait on but time.
 */
export async function reload(server: ServerWrapper): Promise<void> {
    await server.execute('exams reload');
    await sleep(1000);
}

/**
 * {@link withFile} for a file Exams reads: reloaded for {@code body}, and again once the file is
 * back, however the body ends, so a failure leaves nothing changed for the specs after it.
 */
export async function withReloaded(server: ServerWrapper, file: string, rewrite: Rewrite, body: () => Promise<void>): Promise<void> {
    try {
        await withFile(file, rewrite, async () => {
            await reload(server);
            await body();
        });
    } finally {
        await reload(server);
    }
}

/** Runs {@code body} with the exam {@code survivor} gone, as if an operator had given it a new id. */
export function withSurvivorRenamed(server: ServerWrapper, env: Environment, body: () => Promise<void>): Promise<void> {
    return withReloaded(server, examsFile(env, 'exams', 'zz-broken.yml'),
        original => original!.replace(/^survivor:/m, 'survivor-renamed:'), body);
}
