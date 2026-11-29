import { spawn } from 'node:child_process';
import { readFileSync, createWriteStream, existsSync, mkdirSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { createInterface } from 'node:readline';
import { resolve } from 'node:path';
import { stripVTControlCharacters } from 'node:util';

// Run against an already staged disposable dedicated server with the Rewriter repair fixture.
const [directory, javaPath, serverJar, scenario = 'factory'] = process.argv.slice(2);
if (!directory || !javaPath || !serverJar || !['factory', 'station'].includes(scenario)) {
    throw Error('Usage: node scripts/verify-factory-repair.mjs <fixture-directory> <java-executable> <server-jar> [factory|station]');
}
const station = scenario === 'station';
const campaign = station ? 'rdpfieldstation' : 'rdpoldfactory';
const repair = campaign + ' repair';
const operation = station ? 'station_window_repair' : 'factory_repair';
const repairLabel = station ? 'Field station repair' : 'Factory repair';
const cell = station ? '-1192 7 -157' : '-1197 7 -157';
const material = station ? 'minecraft:glass' : 'minecraft:iron_block';
const found = /Successfully found|Successfully matched/;
const root = resolve(directory);
const java = resolve(javaPath);
const world = `${scenario}-repair-replay-${Date.now()}`;
const evidence = resolve(root, world + '-logs');
if (existsSync(resolve(root, world))) throw Error('Fixture world already exists');
mkdirSync(evidence);
const hash = () => createHash('sha256').update(readFileSync(resolve(
    root, world, 'data/rdp_military_core_v4.dat'))).digest('hex');

async function run(label, test) {
    const log = createWriteStream(resolve(evidence, label + '.log'));
    const server = spawn(java, ['-Xms256m', '-Xmx1200m', '-XX:+UseSerialGC', '-XX:ActiveProcessorCount=2',
        '-jar', serverJar, '--world', world, 'nogui'], { cwd: root, windowsHide: true });
    const lines = [];
    const closed = new Promise((ok, reject) => {
        server.on('error', reject);
        server.on('close', code => { log.end(); ok(code); });
    });
    for (const stream of [server.stdout, server.stderr]) {
        createInterface({input: stream}).on('line', line => {
            lines.push(stripVTControlCharacters(line));
            log.write(line + '\n');
        });
    }
    const send = command => {
        log.write('COMMAND ' + command + '\n');
        server.stdin.write(command + '\n');
    };
    const expect = async (pattern, command, retry = false) => {
        let start = command ? lines.length : 0;
        if (command) send(command);
        for (let poll = 0; poll < 4800; poll++) {
            const result = lines.slice(start).find(line => pattern.test(line));
            start = lines.length;
            if (result) { console.log(label + ' ' + result); return result; }
            if (server.exitCode !== null) break;
            if (retry && poll % 80 === 79) send(command);
            await new Promise(ok => setTimeout(ok, 50));
        }
        throw Error('Missing ' + pattern + ' after ' + command);
    };
    try {
        await expect(/\bDone \(/);
        await test(send, expect, lines);
    } finally {
        if (server.exitCode === null) {
            server.stdin.end('stop\n');
            const kill = setTimeout(() => server.kill(), 60000);
            try {
                const code = await closed;
                if (code !== 0) throw Error('Server exit ' + code + ' during ' + label);
            }
            finally { clearTimeout(kill); }
        } else await closed;
    }
    return lines;
}

let site;
let before;
const first = await run('dispatch-first', async (send, expect) => {
    const placement = station ? /Field station ([a-f0-9-]{36})/ : /Old Factory ([a-f0-9-]{36})/;
    site = placement.exec(await expect(placement, campaign + ' place -1200 4 -160', true))[1];
    if (station) {
        await expect(new RegExp('Field station ' + site + ' COMPLETE'), campaign + ' status', true);
        await expect(found, 'testforblock ' + cell + ' ' + material);
        await expect(found, 'testforblock -1191 7 -157 ' + material);
        await expect(/Block placed/, 'setblock ' + cell + ' minecraft:air');
    } else {
        await expect(/committed revision 1/, campaign + ' status', true);
        await expect(/Block placed/, 'setblock -1198 6 -158 minecraft:iron_block');
        await expect(/Block placed/, 'setblock ' + cell + ' ' + material);
        await expect(/committed revision 1/, campaign + ' revise');
        await new Promise(ok => setTimeout(ok, 3000));
        await expect(/committed revision [12]/, campaign + ' revise');
        await expect(/committed revision 2/, campaign + ' status', true);
    }
    await expect(/Site condition recorded/, 'faction site record-condition ' + site +
        ' 9a50baf4-64d9-4c5e-b16f-7cc064ecdaf0 DAMAGED 0');
    await expect(/Site supply recorded/, 'faction site record-supply ' + site +
        ' f3a9ec60-91fa-4b01-8218-4f877fdd7036 2');
    await expect(found, 'testforblock ' + cell + ' minecraft:air');
    await expect(/Block placed/, 'setblock ' + cell + ' minecraft:stone');
    await expect(new RegExp(repairLabel + ' RESERVED'), repair);
    await expect(new RegExp(repairLabel + ' RELEASED SETTLED'), 'faction site inspect ' + site, true);
    await expect(/condition DAMAGED stock 2/, 'faction site inspect ' + site);
    await expect(new RegExp(operation + ' CANCELLED lease_released'), 'faction operations');
    await expect(found, 'testforblock ' + cell + ' minecraft:stone');
    await expect(/Block placed/, 'setblock ' + cell + ' minecraft:air');
    await expect(new RegExp(repairLabel + ' RESERVED'), repair);
    await expect(/dispatched Rewriter job/);
});
if (first.filter(line => line.includes('dispatched Rewriter job')).length !== 1 ||
        first.some(line => /observed Rewriter receipt|settled Rewriter receipt/.test(line))) {
    throw Error('Expected shutdown after a single dispatch and before observing its receipt');
}
const resumed = await run('dispatch-resume', async (send, expect, lines) => {
    await expect(/observed Rewriter receipt/);
    await expect(/settled Rewriter receipt/);
    await expect(/service availability changed to true/);
    await expect(new RegExp(operation + ' COMPLETED repair_settled'), 'faction operations');
    await expect(/condition RESTORED stock 1/, 'faction site inspect ' + site);
    if (lines.some(line => /dispatched Rewriter job/.test(line))) throw Error('Repair redispatched on resume');
    await expect(new RegExp(repairLabel + ' COMMITTED SETTLED'), 'faction site inspect ' + site);
    await expect(found, 'testforblock ' + cell + ' ' + material);
    if (station) {
        await expect(new RegExp('Field station ' + site + ' COMPLETE'), campaign + ' status');
        await expect(found, 'testforblock -1191 7 -157 ' + material);
    }
    before = hash();
    await expect(new RegExp(repairLabel + ' COMMITTED'), repair);
    if (hash() !== before) throw Error('Snapshot changed on repair replay');
    await expect(/Block placed/, 'setblock ' + cell + ' minecraft:air');
    await expect(/service suspended: missing repair block/);
    await expect(/service availability changed to false/);
    await expect(new RegExp(operation + ' COMPLETED repair_settled'), 'faction operations');
    await expect(/condition DAMAGED stock 1 can operate true services available false/,
        'faction site inspect ' + site);
    await expect(new RegExp(repairLabel + ' COMMITTED'), repair);
    await expect(found, 'testforblock ' + cell + ' minecraft:air');
    if (lines.some(line => /dispatched Rewriter job/.test(line)) || lines.filter(line => /settled Rewriter receipt/.test(line)).length !== 1) {
        throw Error('New native dispatch or settlement observed after restart');
    }
});
for (const pattern of [/observed Rewriter receipt/, /settled Rewriter receipt/,
        /service availability changed to true/, /service availability changed to false/]) {
    if (resumed.filter(line => pattern.test(line)).length !== 1) throw Error('Expected exactly one ' + pattern);
}
const damaged = hash();
if (damaged === before) throw Error('Missing loss transition');
await run('dispatch-loss-restart', async (send, expect, lines) => {
    await expect(/condition DAMAGED stock 1 can operate true services available false/,
        'faction site inspect ' + site);
    await expect(new RegExp(repairLabel + ' COMMITTED SETTLED'), 'faction site inspect ' + site);
    await expect(found, 'testforblock ' + cell + ' minecraft:air');
    if (lines.some(line => /dispatched Rewriter job|settled Rewriter receipt|service availability changed/.test(line))) {
        throw Error('New native dispatch or settlement observed after loss restart');
    }
});
if (hash() !== damaged) throw Error('Snapshot changed on damage replay');
console.log('Damage, stock and historic receipt persisted ' + damaged);
console.log('Evidence directory ' + evidence);

