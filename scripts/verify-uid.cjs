// Fresh disposable server only. Copies provider inputs; never touches Lab or prior saves.
const fs = require('node:fs');
const path = require('node:path');
const {spawn} = require('node:child_process');
const {createInterface} = require('node:readline');
const {createHash} = require('node:crypto');
const root = path.resolve(__dirname, '..');
const stamp = new Date().toISOString().replace(/[:.]/g, '-');
const fixture = path.join(root, 'build/release-evidence', 'uid-' + stamp);
const base = path.join(root, 'build/release-evidence/full-war-20261213');
const hash = p => createHash('sha256').update(fs.readFileSync(p)).digest('hex');
async function run(reopen) {
    const logPath = path.join(fixture, reopen ? 'reopen.log' : 'initial.log');
    const log = fs.createWriteStream(logPath, {flags: 'wx'});
    const args = ['-Xms256m', '-Xmx1536m', '-XX:+UseSerialGC', '-XX:ActiveProcessorCount=2', '-XX:TieredStopAtLevel=1',
        '-Drdp.airDefense.fixture=true', '-Drdp.airDefense.fixtureUid=true'];
    if (reopen) args.push('-Drdp.airDefense.fixtureUidResume=true');
    args.push('-jar', 'forge-1.12.2-14.23.5.2859-universal.jar', 'nogui');
    const child = spawn(path.resolve(root, '../jdk-1.8.0/bin/java.exe'), args, {cwd: fixture, windowsHide: true});
    child.stdin.on('error', () => {});
    let passed = false, configuration = false, failed = false;
    const timeout = setTimeout(() => { failed = true; child.stdin.write('stop\n'); setTimeout(() => child.kill(), 15000).unref(); }, 240000);
    for (const stream of [child.stdout, child.stderr]) createInterface({input: stream}).on('line', line => {
        log.write(line + '\n');
        if (line.includes('[uid-fixture]')) console.log(line);
        if (/Loaded military configuration [a-f0-9]{64}/i.test(line)) configuration = true;
        if (line.includes(reopen ? '[uid-fixture] PASS cold UUID/fuse recovery, native HBM blast and no replay'
            : '[uid-fixture] PASS physical sensor, finite excavation and interrupted fuse')) passed = true;
        if (/\[air-defense-fixture\] FAIL|Military site or faction configuration rejected|MixinApplyError|InvalidInjectionException/.test(line)) failed = true;
    });
    const exitCode = await new Promise((resolve, reject) => { child.on('error', reject); child.on('close', resolve); });
    clearTimeout(timeout); await new Promise(resolve => log.end(resolve));
    if (!passed || failed || !configuration || exitCode !== 0) throw Error(`UID ${reopen ? 'reopen' : 'initial'} failed, exit=${exitCode}: ${logPath}`);
    return {reopen, exitCode, logPath};
}
(async () => {
    fs.mkdirSync(fixture, {recursive: true});
    for (const directory of ['mods', 'libraries', 'config', 'structures']) fs.cpSync(path.join(base, directory), path.join(fixture, directory), {recursive: true});
    for (const file of ['forge-1.12.2-14.23.5.2859-universal.jar', 'minecraft_server.1.12.2.jar', 'eula.txt']) fs.copyFileSync(path.join(base, file), path.join(fixture, file));
    const world = 'Air-Defense-Acceptance-UID-' + stamp;
    let properties = fs.readFileSync(path.join(base, 'server.properties'), 'utf8').replace(/^level-name=.*$/m, 'level-name=' + world)
        .replace(/^level-type=.*$/m, 'level-type=flat').replace(/^server-port=.*$/m, 'server-port=25589')
        .replace(/^spawn-animals=.*$/m, 'spawn-animals=true');
    properties += '\nspawn-protection=0\n'; fs.writeFileSync(path.join(fixture, 'server.properties'), properties);
    const sitesPath = path.join(fixture, 'config/rdp-military-core/v3/recurrent-complex-sites.json');
    const sites = JSON.parse(fs.readFileSync(sitesPath, 'utf8'));
    sites.registeredRosters = (sites.registeredRosters || []).filter(row => row.facility !== 'rpuc_forward_base');
    sites.registeredRosters.push({id: 'uid_fixture', faction: 'rdp:rduc', facility: 'rpuc_forward_base', dimensions: [0],
        uid: [{id: 'seismic', offset: [2, 0, 2], initialStock: 2}]});
    fs.writeFileSync(sitesPath, JSON.stringify(sites, null, 2));
    for (const name of ['rdp-military-core-1.0.0.jar', 'rdp-military-core-1.0.0-air-defense-fixture.jar']) fs.copyFileSync(path.join(root, 'build/libs', name), path.join(fixture, 'mods', name));
    const candidateSha256 = hash(path.join(fixture, 'mods/rdp-military-core-1.0.0.jar'));
    const fixtureSha256 = hash(path.join(fixture, 'mods/rdp-military-core-1.0.0-air-defense-fixture.jar'));
    console.log('UID disposable server: ' + fixture);
    const runs = [await run(false), await run(true)];
    const report = {scope: 'Reduced dedicated server; physical UID sensor, HBM mining charge and cold recovery only',
        candidateSha256, fixtureSha256, sitesSha256: hash(sitesPath), world, runs};
    fs.writeFileSync(path.join(fixture, 'evidence.json'), JSON.stringify(report, null, 2), {flag: 'wx'});
    console.log('PASS UID dedicated acceptance: ' + path.join(fixture, 'evidence.json'));
})().catch(error => { console.error(error); process.exitCode = 1; });
