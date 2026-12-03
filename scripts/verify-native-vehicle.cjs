// Run only against an isolated disposable server; this scenario creates a native aircraft.
const {spawn} = require('node:child_process');
const {createInterface} = require('node:readline');
const {createWriteStream, existsSync} = require('node:fs');
const {resolve} = require('node:path');
const {setTimeout: sleep} = require('node:timers/promises');
const {stripVTControlCharacters} = require('node:util');
const [fixture, mode = 'present', label = mode] = process.argv.slice(2);
if (!fixture || !['present', 'missing', 'reopen'].includes(mode)) {
    throw Error('Usage: node verify-native-vehicle.cjs <disposable-fixture> [present|missing|reopen] [log-label]');
}
const root = resolve(fixture);
const expectHardpoints = process.env.RDP_EXPECT_HARDPOINTS === '1';
const emptyHardpoints = /Native hardpoints (?:stored|mounted)=0 unmapped=0 externalMass=0\.0 revision=\d+/;
const log = createWriteStream(resolve(root, 'observation-' + label + '.log'), {flags: 'wx'});
const launcher = existsSync(resolve(root, 'cleanroom-0.6.12-alpha.jar'))
    ? 'cleanroom-0.6.12-alpha.jar' : 'forge-2864.jar';
const server = spawn(process.env.RDP_FIXTURE_JAVA || 'java',
    ['-Xmx1400m', '-XX:+UseSerialGC', '-XX:ActiveProcessorCount=2', '-jar', launcher, 'nogui'],
    {cwd: root, windowsHide: true});
const lines = [];
let cursor = 0;
const closed = new Promise((ok, reject) => {server.on('error', reject); server.on('close', ok);});
server.stdin.on('error', () => {});
for (const pipe of [server.stdout, server.stderr]) createInterface({input: pipe}).on('line', raw => {
    const line = stripVTControlCharacters(raw).trim();
    if (line && line !== '>') {lines.push(line); log.write(line + '\n');}
});
async function expect(pattern, command) {
    const start = command ? lines.length : cursor;
    if (command) {log.write('COMMAND ' + command + '\n'); server.stdin.write(command + '\n');}
    const deadline = Date.now() + (command ? 45000 : 210000);
    while (Date.now() < deadline && server.exitCode === null) {
        const index = lines.findIndex((line, index) => index >= start && pattern.test(line));
        if (index >= 0) {cursor = index + 1; console.log(lines[index]); return lines[index];}
        await sleep(350);
    }
    throw Error('Missing ' + pattern + ' after ' + command);
}
const id = '00000000-0000-0000-0000-000000000259';
const inspect = 'faction native vehicle 0 ' + id;
(async () => {
    try {
        await expect(/Done \(/);
        if (mode === 'missing') {
            await expect(/McHeliCE unavailable; no native vehicle state/, inspect);
            return;
        }
        await expect(/Dimension is not loaded; native vehicle state UNKNOWN/,
            'faction native vehicle 123456 ' + id);
        await expect(/Vehicle observation rejected/, 'faction native vehicle 0 invalid-uuid');
        await expect(/No live loaded McHeliCE vehicle with that UUID/,
            'faction native vehicle 0 00000000-0000-0000-0000-000000000260');
        await expect(/AVIATION_OBSERVER_READY/, 'say RDP_AVIATION_OBSERVER 8.5 65 8.5');
        if (mode === 'present') {
            await expect(/Successfully summoned|Summoned new|Object successfully summoned/,
                'summon mcheli:mch.e.heli 8 70 8 {TypeName:"ah-1z",UUIDMost:0L,UUIDLeast:601L,AcFuel:80,AcWeaponsAmmo:[I;10]}');
        }
        await expect(/model=ah-1z destroyed=false fuel=80\//, inspect);
        await expect(/Native inventory occupied=.*sampledSlots=.*totalSlots=/);
        if (expectHardpoints) await expect(emptyHardpoints);
        const weapon = await expect(/Equipment set=0 .*magazine=\d+\/\d+ reserve=\d+ maxAmmo=\d+ cooldown=/);
        if (process.env.RDP_EXPECT_INTERCEPTION_FLAGS === '1'
                && !/canLockMissile=(true|false) canBeIntercepted=(true|false)/.test(weapon)) {
            throw Error('Missing native interception flags');
        }
        const counts = /magazine=(\d+)\/\d+ reserve=(\d+)/.exec(weapon);
        if (Number(counts[1]) + Number(counts[2]) !== 10) throw Error('Native ammunition does not match the seeded ten units');
        await expect(/Choose page 1 through/, inspect + ' 999999');
        await expect(/Choose page 1 through/, inspect + ' 0');
        await expect(/model=ah-1z destroyed=false fuel=80\//, inspect);
        if (expectHardpoints) await expect(emptyHardpoints);
        const replay = await expect(/Equipment set=0 .*magazine=\d+\/\d+ reserve=\d+ maxAmmo=\d+ cooldown=/);
        const ammo = line => /magazine=\d+\/\d+ reserve=\d+ maxAmmo=\d+/.exec(line)[0];
        if (ammo(weapon) !== ammo(replay)) throw Error('Read-only inspection changed native ammunition');
        await expect(/Saved the world|Saved the game/, 'save-all');
    } finally {
        if (server.exitCode === null) {
            server.stdin.end('stop\n');
            const kill = setTimeout(() => server.kill(), 25000);
            try {if (await closed !== 0) throw Error('Server did not stop cleanly');}
            finally {clearTimeout(kill);}
        }
        log.end();
    }
})().catch(error => {console.error(error.message); process.exitCode = 1;});
