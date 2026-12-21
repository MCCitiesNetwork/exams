import fs from 'node:fs';
import path from 'node:path';
import { examsFolder, type ServerEnvironment } from './paths.js';

/** A file in Exams' data folder on the test's server. */
export function examsFile(env: ServerEnvironment, ...parts: string[]): string {
    return path.join(examsFolder(env), ...parts);
}

/**
 * Rewrites a file for the length of {@code body}, and puts it back however {@code body} ends. With
 * {@code rewrite} returning null the file is deleted for that time.
 */
export async function withFile<T>(file: string, rewrite: (original: string | null) => string | null,
                                  body: () => Promise<T>): Promise<T> {
    const original = fs.existsSync(file) ? fs.readFileSync(file, 'utf8') : null;
    const changed = rewrite(original);
    if (changed === null) fs.rmSync(file, { force: true });
    else fs.writeFileSync(file, changed);
    try {
        return await body();
    } finally {
        if (original === null) fs.rmSync(file, { force: true });
        else fs.writeFileSync(file, original);
    }
}
