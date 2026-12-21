import fs from 'node:fs';
import path from 'node:path';
import yaml from 'js-yaml';
import { E2E_ROOT, MODULE_ROOT } from './paths.js';

/** messages.yml as Exams ships it: every wording a spec asserts on comes from here. */
const shipped = yaml.load(fs.readFileSync(path.join(MODULE_ROOT, 'src', 'main', 'resources', 'messages.yml'), 'utf8')) as Record<string, unknown>;

function lookUp(key: string): string {
    const found = key.split('.').reduce<unknown>((node, part) => (node as Record<string, unknown> | undefined)?.[part], shipped);
    if (typeof found !== 'string') throw new Error(`messages.yml has no message ${key}`);
    return found;
}

/** MiniMessage's styling tags: what a player never sees. Any other <word> is shown as written. */
const STYLE_TAGS = new Set(['black', 'dark_blue', 'dark_green', 'dark_aqua', 'dark_red', 'dark_purple', 'gold', 'gray',
    'grey', 'dark_gray', 'dark_grey', 'blue', 'green', 'aqua', 'red', 'light_purple', 'yellow', 'white', 'bold', 'b',
    'italic', 'i', 'em', 'underlined', 'u', 'strikethrough', 'st', 'obfuscated', 'obf', 'reset', 'color', 'colour', 'c',
    'hover', 'click', 'gradient', 'rainbow', 'font', 'insertion']);

/** MiniMessage as a player reads it: the styling gone, the text kept. */
export function plain(miniMessage: string): string {
    return miniMessage.replace(/<\/?([a-z_#][a-z0-9_]*)(?::[^<>]*)?>/gi, (tag, name: string) =>
        name.startsWith('#') || STYLE_TAGS.has(name.toLowerCase()) ? '' : tag);
}

/** The prefix as a player sees it. */
export const PREFIX = plain(lookUp('prefix'));

/** Every key a spec built an expected wording from, written out when the run ends (see checkE2eCoverage). */
const used = new Set<string>();
process.on('exit', () => {
    const out = path.join(E2E_ROOT, 'generated', 'coverage');
    fs.mkdirSync(out, { recursive: true });
    fs.writeFileSync(path.join(out, `messages-${process.pid}.json`), JSON.stringify([...used].sort()));
});

/**
 * One message of messages.yml as the player reads it, with its placeholders filled. A value goes
 * in after the tags are gone, as Exams' own values do, so "/find <item>" stays as written.
 */
export function message(key: string, values: Record<string, string | number> = {}): string {
    used.add(key);
    if (lookUp(key).includes('<prefix>')) used.add('prefix');
    const marked = lookUp(key).replace(/<([a-z-]+)>/g, (tag, name: string) =>
        name === 'prefix' ? '\u0001prefix\u0001' : name in values ? `\u0001${name}\u0001` : tag);
    return plain(marked).replace(/\u0001([a-z-]+)\u0001/g, (_, name: string) =>
        name === 'prefix' ? PREFIX : String(values[name]));
}

/** Escapes text for a RegExp. */
function literal(text: string): string {
    return text.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
}

/**
 * One message as a RegExp of the whole line, where a value given as a RegExp stands for whatever
 * varies: a time, a date. Recorded for the ledger as {@link message} is.
 */
export function pattern(key: string, values: Record<string, string | number | RegExp> = {}): RegExp {
    return new RegExp(`^${fragment(key, values).source}$`);
}

/** {@link pattern} without the anchors, to stand for a value inside another message. */
export function fragment(key: string, values: Record<string, string | number | RegExp> = {}): RegExp {
    const fixed: Record<string, string> = {};
    const varying = new Map<string, RegExp>();
    for (const [name, value] of Object.entries(values)) {
        if (value instanceof RegExp) {
            const marker = `\u0002${varying.size}\u0002`;
            varying.set(marker, value);
            fixed[name] = marker;
        } else {
            fixed[name] = String(value);
        }
    }
    let source = literal(message(key, fixed));
    for (const [marker, value] of varying) source = source.replace(marker, `(?:${value.source})`);
    return new RegExp(source);
}

export type Outcome = 'passed' | 'failed' | 'timed-out' | 'cancelled' | 'abandoned';

/** One row of /exams history, any date. */
export function historyRow(exam: string, outcome: Outcome | RegExp, score: number | RegExp): RegExp {
    const shown = outcome instanceof RegExp ? outcome : message(`history.outcome.${outcome}`);
    return pattern('history.row', { exam, date: /\d{4}-\d{2}-\d{2} \d{2}:\d{2}/, outcome: shown, score });
}

/** The keys of messages.yml, dotted: what the coverage ledger is checked against. */
export function messageKeys(): string[] {
    const keys: string[] = [];
    const walk = (node: unknown, prefix: string) => {
        for (const [key, value] of Object.entries(node as Record<string, unknown>)) {
            const dotted = prefix ? `${prefix}.${key}` : key;
            if (typeof value === 'string') keys.push(dotted);
            else walk(value, dotted);
        }
    };
    walk(shipped, '');
    return keys;
}

/** A console reply as text: RCON sends colours as section-sign codes. */
export function consoleText(reply: string): string {
    return reply.replace(/\u00a7[0-9a-fk-orx]/gi, '').trim();
}
