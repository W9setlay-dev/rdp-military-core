// Disposable native-provider regression and separate-process restart acceptance.
const fs = require('node:fs');
const path = require('node:path');
const {spawn} = require('node:child_process');
const {createHash} = require('node:crypto');
const {createInterface} = require('node:readline');
const root = path.resolve(__dirname, '..');
const fixture = fs.realpathSync(path.resolve(process.argv[2] || 'build/release-evidence/structure-fixes-20261215-server'));
const relative = path.relative(fs.realpathSync(path.join(root, 'build/release-evidence')), fixture);
if (!relative || relative.startsWith('..') || path.isAbsolute(relative)) throw Error('Use a disposable server below build/release-evidence.');
const properties = fs.readFileSync(path.join(fixture, 'server.properties'), 'utf8');
const world = /^level-name=(.+)$/m.exec(properties)?.[1].trim();
if (!world || !/^Structure-Regression-[\w-]+$/.test(world) || fs.existsSync(path.join(fixture, world)))
    throw Error('Use a fresh Structure-Regression-* disposable world.');
const java = process.env.RDP_FIXTURE_JAVA || path.join(root, '../jdk-1.8.0/bin/java.exe');
const hash = file => createHash('sha256').update(fs.readFileSync(file)).digest('hex');
const stamp = new Date().toISOString().replace(/[:.]/g, '-');
const spawners = process.argv.includes('--spawners');
if (spawners) {
    const config = path.join(fixture, 'config/Techguns.cfg');
    const original = fs.readFileSync(config, 'utf8');
    if (!/B:doWorldspawn=(true|false)/.test(original)) throw Error('Missing native Techguns worldgen setting.');
    const backup = config + '.before-spawner-fixture';
    if (!fs.existsSync(backup)) fs.writeFileSync(backup, original, {flag: 'wx'});
    // Keep randomly generated structures away from the fixture's controlled admission footprints.
    fs.writeFileSync(config, original.replace(/^([ \t]*B:doWorldspawn=)true(?=\r?$)/m, '$1false'));
}
async function run(resume) {
    const logPath = path.join(fixture, `${stamp}-${resume ? 'restart' : 'initial'}.log`);
    const log = fs.createWriteStream(logPath, {flags: 'wx'});
    const args = ['-Xms256m', '-Xmx1536m', '-XX:+UseSerialGC', '-XX:ActiveProcessorCount=2', '-XX:TieredStopAtLevel=1',
        spawners ? '-Drdp.spawner.fixture=true' : '-Drdp.structure.fixture=true'];
    if (resume) args.push(spawners ? '-Drdp.spawner.fixtureResume=true' : '-Drdp.structure.fixtureResume=true');
    args.push('-jar', 'forge-1.12.2-14.23.5.2847-universal.jar', 'nogui');
    const child = spawn(java, args, {cwd: fixture, windowsHide: true, stdio: ['pipe', 'pipe', 'pipe']});
    let failed = false;
    const providerWarnings = new Set();
    const expected = spawners ? [resume
        ? 'PASS restart preserves native spawners, entity ownership and actor identities'
        : 'PASS native RDUC and Chaos spawners bind delayed linked troops and all Techguns types without stealing ownership']
        : resume ? ['PASS restart preserves assignment and placement receipt'] : [
        'PASS unloaded Techguns placement waits and assigns after loading',
        'PASS native HBM bindings preserve ownership and ground deployment authority',
        'PASS manual RC receipt assigns faction and deploys configured roster'];
    const seen = new Set();
    for (const stream of [child.stdout, child.stderr]) {
        stream.pipe(log, {end: false});
        createInterface({input: stream}).on('line', line => {
            const marker = spawners ? '[spawner-fixture]' : '[structure-regression]';
            if (line.includes(marker)) console.log(line);
            for (const assertion of expected) if (line.includes(marker + ' ' + assertion)) seen.add(assertion);
            if (/\[(structure-regression|spawner-fixture)\] FAIL|Military site or faction configuration rejected|MixinApplyError|InvalidInjectionException/.test(line)) failed = true;
            if (/NoClassDefFoundError|npcEntityCapabilities\(\).*Error register wrapper/.test(line)) providerWarnings.add(line);
        });
    }
    let timedOut = false;
    const timeout = setTimeout(() => { timedOut = true; child.kill(); }, 240000);
    const exitCode = await new Promise((resolve, reject) => {
        child.once('error', reject);
        child.once('close', resolve);
    }).finally(() => clearTimeout(timeout));
    await new Promise(resolve => log.end(resolve));
    if (timedOut || exitCode !== 0 || failed || seen.size !== expected.length)
        throw Error(`Structure acceptance failed: resume=${resume}, exit=${exitCode}, timeout=${timedOut}, assertions=${seen.size}/${expected.length}; ${logPath}`);
    return {resume, exitCode, assertions: [...seen], providerWarnings: [...providerWarnings], logPath};
}
(async () => {
    const report = {world, mode: spawners ? 'spawners' : 'structures', scope: 'Reduced Forge 2847 dedicated server; not exact Cleanroom client acceptance',
        candidateSha256: hash(path.join(fixture, 'mods/rdp-military-core-1.0.0.jar')),
        fixtureSha256: hash(path.join(fixture, 'mods/rdp-military-core-1.0.0-air-defense-fixture.jar')),
        runs: []};
    report.runs.push(await run(false));
    report.runs.push(await run(true));
    const output = path.join(fixture, `${stamp}-evidence.json`);
    fs.writeFileSync(output, JSON.stringify(report, null, 2) + '\n', {flag: 'wx'});
    console.log(output);
})().catch(error => { console.error(error); process.exitCode = 1; });
