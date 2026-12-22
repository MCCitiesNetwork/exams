import { expect } from '@plugwright/runner';
import { probe } from '../support/console.js';
import { ENVIRONMENTS, testIn } from '../support/envs.js';
import { LOADED_EXAMS } from '../support/fixtures.js';
import { logged, neverLogged } from '../support/log.js';

const test = testIn([ENVIRONMENTS.vault]);

test('Exams enables with Vault and reports what it loaded', async ({ server }) => {
    await logged(server, /Exam fees go through Vault \(EssentialsX? Economy\)/);
    await logged(server, `Loaded ${LOADED_EXAMS} exams`);
    await logged(server, 'PROBE ready');
    expect(await probe(server, 'plugin Exams')).toBe('plugin Exams enabled');
});

test('every broken exam is skipped with its reason and the rest load', async ({ server }) => {
    const skipped: [string, RegExp][] = [
        ['smoke', /another file already defines it/],
        ['no-questions', /the exam has no questions/],
        ['mismatched-responses', /questions has 1 entries but responses has 2/],
        ['answer-out-of-range', /responses\.0 is 5 but question 0 has 2 answers/],
        ['bad-pass-score', /meta\.min_pass_score is not a number: most of them/],
        // Not 0, which would make the exam free or its time unlimited.
        ['cost-not-a-number', /meta\.cost is not a number: 4,000/],
        ['infinite-cost', /meta\.cost is not a number: Infinity/],
        ['time-limit-with-a-unit', /meta\.time-limit-seconds is not a number: 10m/],
        ['negative-cost', /meta\.cost must not be negative/],
        // More questions per attempt than the exam has is a mistake, not "all of them".
        ['too-many-per-attempt', /meta\.questions-per-attempt is 3 but the exam has 1 questions/],
        ['negative-cooldown', /meta\.retake-cooldown-seconds must not be negative/],
        ['negative-time-limit', /meta\.time-limit-seconds must not be negative/],
        ['no-question-text', /questions\.0 has no question/],
        ['twenty-seven-answers', /questions\.0 needs 1 to 26 answers/],
    ];
    for (const [id, reason] of skipped) {
        await logged(server, new RegExp(`Skipped exam '${id}' in exams/zz-broken\\.yml: ${reason.source}`));
    }
    await logged(server, /Skipped exams\/zz-syntax\.yml: zz-syntax\.yml cannot be read: while parsing a flow sequence/);
});

test('requirements that cannot be checked and unknown prerequisites are warned about', async ({ server }) => {
    await logged(server, /Exam 'stat-typed' in exams\/requirements\.yml cannot be started until stat-typed\.meta\.predicates\.statistics is fixed: MINE_BLOCK is not a statistic Exams can read/);
    await logged(server, /Exam 'bad-operator' in exams\/requirements\.yml cannot be started until bad-operator\.meta\.predicates\.statistics-2 is fixed: operator AT_LEAST is not GREATER_THAN, EQUAL or LESS_THAN/);
    await logged(server, /Exam 'bad-operator' in exams\/requirements\.yml cannot be started until bad-operator\.meta\.predicates\.karma is fixed: unknown predicate/);
    await logged(server, /Exam 'bad-value' in exams\/requirements\.yml cannot be started until bad-value\.meta\.predicates\.statistics is fixed: value is not a number: 72,000/);
    await logged(server, /Exam 'bad-value' in exams\/requirements\.yml cannot be started until bad-value\.meta\.predicates\.permission is fixed: required-nodes is missing or empty/);
    await logged(server, "Exam 'prereq-ghost' requires a pass of 'ghost-exam', which no loaded exam has as its id");
});

test('with LuckPerms installed there is no warning about rewards', async ({ server }) => {
    await neverLogged(server, /Without LuckPerms/);
    await neverLogged(server, /has rewards, but LuckPerms is not/);
});

test('nothing went wrong while the server started', async ({ server }) => {
    // An exception from Exams at start would be logged with its class name.
    await neverLogged(server, /\[Exams\].*(Exception|Error enabling)/);
});
