import { spawn } from 'node:child_process';
import { createHash } from 'node:crypto';
import { createWriteStream, existsSync, mkdirSync, readFileSync, realpathSync } from 'node:fs';
import { resolve, sep } from 'node:path';
import { createInterface } from 'node:readline';
import { stripVTControlCharacters } from 'node:util';

const [rootArg, java, loader = 'forge-2864.jar', resultName = 'forge'] = process.argv.slice(2);
const evidence = realpathSync(resolve('build/v4-evidence'));
const root = realpathSync(rootArg);
if (!root.startsWith(evidence + sep) || !/^[a-z0-9-]+$/.test(resultName)) {
    throw new Error('Use a disposable profile under build/v4-evidence');
}
const properties = readFileSync(resolve(root, 'server.properties'), 'utf8');
if (!/^server-ip=127\.0\.0\.1\r?$/m.test(properties) || !/^online-mode=true\r?$/m.test(properties)) {
    throw new Error('Expected an authenticated server bound to localhost');
}
const level = /^level-name=([a-z0-9-]+)\r?$/m.exec(properties)?.[1];
if (!level) throw new Error('Expected a disposable level name');
const oldSave = resolve(root, level, 'data/rdp_military_core_v3.dat');
const newSave = resolve(root, level, 'data/rdp_military_core_v4.dat');
const hash = path => createHash('sha256').update(readFileSync(path)).digest('hex');
const results = resolve(evidence, resultName + '-runs');
mkdirSync(results, { recursive: true });

async function run(label, marker, afterStart) {
    const out = createWriteStream(resolve(results, label + '.log'));
    const child = spawn(java, ['-Xms256m', '-Xmx1200m', '-XX:+UseSerialGC', '-XX:ActiveProcessorCount=2',
        '-Drdpv4.fixture=true', '-jar', loader, 'nogui'], { cwd: root, windowsHide: true });
    const seen = [];
    let wake;
    const closed = new Promise((done, reject) => {
        child.on('error', reject);
        child.on('close', (code, signal) => {
            out.end();
            wake?.();
            done({ code, signal });
        });
    });
    for (const stream of [child.stdout, child.stderr]) {
        const lines = createInterface({ input: stream });
        lines.on('line', line => {
            out.write(line + '\n');
            seen.push(stripVTControlCharacters(line));
            wake?.();
        });
    }
    async function expect(pattern, timeout = 90000) {
        const start = Date.now();
        while (Date.now() - start < timeout) {
            const line = seen.find(value => pattern.test(value));
            if (line) { console.log(label + ' ' + line); return; }
            if (child.exitCode !== null) break;
            await new Promise(done => {
                const timer = setTimeout(done, 250);
                wake = () => { clearTimeout(timer); done(); };
            });
        }
        throw new Error('Missing ' + pattern + ' in ' + resolve(results, label + '.log'));
    }
    try {
        await expect(marker);
        if (afterStart) await afterStart(child, expect);
    } finally {
        if (child.exitCode === null && !child.killed) {
            child.stdin.end('stop\n');
            const timer = setTimeout(() => child.kill(), 20000);
            try { await closed; } finally { clearTimeout(timer); }
        } else {
            await closed;
        }
    }
}

if (existsSync(oldSave) && !existsSync(newSave)) {
    const before = hash(oldSave);
    await run('migration', /RDP_V4_PROBE WAITING_FOR_EXPLICIT_MIGRATION/, async (child, expect) => {
        child.stdin.write('faction config migrate-save dry-run\n');
        await expect(/Prior Military snapshot is readable/);
        if (existsSync(newSave) || hash(oldSave) !== before) throw new Error('Dry run changed saved state');
        child.stdin.write('faction config migrate-save apply\n');
        await expect(/V4 snapshot written. Original snapshot retained/);
        if (!existsSync(newSave) || hash(oldSave) !== before) throw new Error('Migration did not preserve V3');
        console.log('migration original V3 sha256 ' + before + ' V4 sha256 ' + hash(newSave));
    });
}
if (process.env.RDP_V4_RESTART_ONLY === '1') {
    const firstLog = readFileSync(resolve(results, 'first.log'), 'utf8');
    if (!/RDP_V4_PROBE PASS native CustomNPCs admission, finish and payout guarded/.test(firstLog)) {
        throw new Error('Restart-only requires a successful first-run probe');
    }
} else {
    await run('first', /RDP_V4_PROBE PASS native CustomNPCs admission, finish and payout guarded/, async (child, expect) => {
        child.stdin.write('forge tps\n');
        await expect(/Overall\s*: Mean tick time/);
    });
}
const beforeRestart = hash(newSave);
await run('restart', /RDP_V4_PROBE PASS restart suspended mission and zero credit/);
console.log('V4 saved sha256 before restart ' + beforeRestart + ' after restart ' + hash(newSave));
