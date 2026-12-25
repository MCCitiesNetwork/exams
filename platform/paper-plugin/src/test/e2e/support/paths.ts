import { fileURLToPath } from 'node:url';
import path from 'node:path';

/** src/test/e2e: compiled specs run from dist/, two folders below it. */
export const E2E_ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..', '..');

/** The repository's platform/paper-plugin folder. */
export const MODULE_ROOT = path.resolve(E2E_ROOT, '..', '..', '..');
