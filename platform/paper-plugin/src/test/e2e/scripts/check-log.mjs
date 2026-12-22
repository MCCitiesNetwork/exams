// Reads the server logs of one environment's run and fails on anything from Exams the specs did not
// ask for: a warning or error not matched by fixtures/expected-log.yml, or any stack trace through
// Exams' classes. The specs provoke many warnings on purpose (broken exam files, a locked database);
// each is listed there, with the spec that causes it.
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import zlib from 'node:zlib';
import yaml from 'js-yaml';

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const environment = process.argv[2];
if (!environment) {
    console.error('usage: check-log.mjs <environment>');
    process.exit(2);
}
const expected = yaml.load(fs.readFileSync(path.join(root, 'fixtures', 'expected-log.yml'), 'utf8')) ?? {};
const patterns = [...(expected.all ?? []), ...(expected[environment] ?? [])].map(entry => new RegExp(entry));

const logs = path.join(root, 'generated', environment, 'run', 'logs');
// Paper rolls latest.log into a .log.gz as it starts, so a spec that restarts the server leaves
// the earlier part of the run in archives.
const files = fs.existsSync(logs) ? fs.readdirSync(logs).filter(name => /\.log(\.gz)?$/.test(name)) : [];
if (files.length === 0) {
    console.error(`No server log in ${logs}: run the live tests of ${environment} first.`);
    process.exit(1);
}
const read = name => {
    const bytes = fs.readFileSync(path.join(logs, name));
    return (name.endsWith('.gz') ? zlib.gunzipSync(bytes) : bytes).toString('utf8');
};
const lines = files.flatMap(name => read(name).split('\n'));

const unexpected = [];
for (let i = 0; i < lines.length; i++) {
    const line = lines[i];
    const fromExams = /(WARN|ERROR)\]: \[Exams\]/.test(line);
    // Paper names the jar first: "at exams-paper-2.0.0.jar//com.minecraftcitiesnetwork.exams...".
    const traceThroughExams = /^\s+at (?:\S+\/\/)?com\.minecraftcitiesnetwork\.exams\.(?!probe)/.test(line);
    if (traceThroughExams) {
        // Report the logged line the trace is under, once. The exception's own text can take many lines.
        let start = i;
        while (start > 0 && !/^\[\d\d:\d\d:\d\d\]/.test(lines[start])) start--;
        const head = lines[start];
        if (!patterns.some(pattern => pattern.test(head)) && !unexpected.includes(head)) unexpected.push(head);
        continue;
    }
    if (fromExams && !patterns.some(pattern => pattern.test(line))) unexpected.push(line);
}
console.log(`${environment}: ${lines.length} log lines read, ${unexpected.length} unexpected from Exams.`);
for (const line of unexpected) console.error(`  ${line}`);
process.exit(unexpected.length > 0 ? 1 : 0);
