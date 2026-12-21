import { fileURLToPath } from 'node:url';
import path from 'node:path';

/** src/test/e2e: compiled specs run from dist/, two folders below it. */
export const E2E_ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..', '..');

/** The repository's platform/paper-plugin folder. */
export const MODULE_ROOT = path.resolve(E2E_ROOT, '..', '..', '..');

/** What the runner says of the environment a test runs in. */
export interface ServerEnvironment {
    directory?(): string | null;
}

/** The server's folder on this machine. A local environment always has one. */
export function runDir(env: ServerEnvironment): string {
    const directory = env.directory?.();
    if (!directory) throw new Error('this environment has no server folder on this machine');
    return directory;
}

/** Exams' data folder on the test's server. */
export function examsFolder(env: ServerEnvironment): string {
    return path.join(runDir(env), 'plugins', 'Exams');
}
