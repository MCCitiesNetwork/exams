// Fails when a message of the shipped messages.yml is neither asserted by some live spec nor listed,
// with its reason, in fixtures/uncovered-messages.yml. The specs record every key they build an
// expected wording from (support/text.ts) into generated/coverage/, one file per runner process;
// every environment's run adds its own, so run this after all of them.
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import yaml from 'js-yaml';

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const moduleRoot = path.resolve(root, '..', '..', '..');
const shipped = yaml.load(fs.readFileSync(path.join(moduleRoot, 'src', 'main', 'resources', 'messages.yml'), 'utf8'));
const { 'only-in': onlyIn = {}, ...exempt } =
    yaml.load(fs.readFileSync(path.join(root, 'fixtures', 'uncovered-messages.yml'), 'utf8')) ?? {};
// An environment that did not run, such as treasury without -PtreasuryRelease, excuses the
// messages only its specs can assert. Gradle passes it as --without=<environment>.
const without = process.argv.filter(arg => arg.startsWith('--without=')).map(arg => arg.substring('--without='.length));
const excused = new Set(without.flatMap(environment => onlyIn[environment] ?? []));

const keys = [];
(function walk(node, prefix) {
    for (const [key, value] of Object.entries(node)) {
        const dotted = prefix ? `${prefix}.${key}` : key;
        if (typeof value === 'string') keys.push(dotted);
        else walk(value, dotted);
    }
})(shipped, '');

const folder = path.join(root, 'generated', 'coverage');
const used = new Set();
for (const file of fs.existsSync(folder) ? fs.readdirSync(folder) : []) {
    for (const key of JSON.parse(fs.readFileSync(path.join(folder, file), 'utf8'))) used.add(key);
}
if (used.size === 0) {
    console.error('No coverage recorded: run the live tests first.');
    process.exit(1);
}

const missing = keys.filter(key => !used.has(key) && !(key in exempt) && !excused.has(key));
const stale = Object.keys(exempt).filter(key => !keys.includes(key) || used.has(key));
console.log(`${keys.length} messages: ${keys.filter(key => used.has(key)).length} asserted live, `
    + `${Object.keys(exempt).length} exempt with a reason`
    + (excused.size > 0 ? `, ${excused.size} not checked because ${without.join(', ')} did not run.` : '.'));
for (const key of stale) console.error(`  exempt but ${keys.includes(key) ? 'now asserted' : 'gone from messages.yml'}: ${key}`);
for (const key of missing) console.error(`  never asserted: ${key}`);
process.exit(missing.length + stale.length > 0 ? 1 : 0);
