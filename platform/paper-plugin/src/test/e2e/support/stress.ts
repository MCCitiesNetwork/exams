import fs from 'node:fs';
import path from 'node:path';
import { sleep } from '@plugwright/runner';
import type { ServerWrapper } from '@plugwright/runner';
import { probe } from './console.js';
import { E2E_ROOT } from './paths.js';

export interface TickSample {
    at: number;
    /** The average of the ticks since the previous sample. */
    mspt: number;
    /** The slowest tick since the previous sample. */
    max: number;
    tps: number;
}

/** Samples until stopped. */
export interface TickSampler {
    stop: () => Promise<TickSample[]>;
}

/** The slowest tick any sample saw, and the worst average. */
export function worst(samples: TickSample[]): { maxTickMs: number; maxAverageMs: number; minTps: number; samples: number } {
    return {
        maxTickMs: Math.max(...samples.map(s => s.max)),
        maxAverageMs: Math.max(...samples.map(s => s.mspt)),
        minTps: Math.min(...samples.map(s => s.tps)),
        samples: samples.length,
    };
}

/** Reads the server's tick time every {@code everyMs} until stopped, from the moment it resolves. */
export async function sampleTicks(server: ServerWrapper, everyMs = 500): Promise<TickSampler> {
    // The first answer's slowest tick covers everything since the last read; it only resets.
    await probe(server, 'tick');
    const samples: TickSample[] = [];
    let running = true;
    const read = async () => {
        const answer = await probe(server, 'tick').catch(() => null);
        const match = answer && /mspt=([\d.]+) max=([\d.]+) ticks=\d+ tps=([\d.]+)/.exec(answer);
        if (match) samples.push({ at: Date.now(), mspt: Number(match[1]), max: Number(match[2]), tps: Number(match[3]) });
    };
    const loop = (async () => {
        while (running) {
            await sleep(everyMs);
            if (running) await read();
        }
    })();
    return {
        stop: async () => {
            running = false;
            await loop;
            // The ticks since the last sample count too.
            await read();
            return samples;
        },
    };
}

export function percentile(values: number[], p: number): number {
    if (values.length === 0) return NaN;
    const sorted = [...values].sort((a, b) => a - b);
    return sorted[Math.min(sorted.length - 1, Math.ceil((p / 100) * sorted.length) - 1)];
}

/** Adds one measurement to generated/stress-report.json, so a run leaves its numbers behind. */
export function report(name: string, values: Record<string, unknown>): void {
    const file = path.join(E2E_ROOT, 'generated', 'stress-report.json');
    fs.mkdirSync(path.dirname(file), { recursive: true });
    const existing = fs.existsSync(file) ? JSON.parse(fs.readFileSync(file, 'utf8')) as Record<string, unknown> : {};
    existing[name] = { ...values, at: new Date().toISOString() };
    fs.writeFileSync(file, JSON.stringify(existing, null, 2));
    console.log(`STRESS ${name}: ${JSON.stringify(values)}`);
}
