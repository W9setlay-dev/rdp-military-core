// Native air-defence assertions, followed by a separate JVM reopening the same save.
const {spawn} = require('node:child_process');
const {createInterface} = require('node:readline');
const fs = require('node:fs');
const path = require('node:path');
const {createHash} = require('node:crypto');
const {setTimeout: sleep} = require('node:timers/promises');
const root = path.resolve(__dirname, '..');
const fixture = fs.realpathSync(path.resolve(process.argv[2] || 'build/release-evidence/layered-air-defense-forge-server'));
const evidenceRoot = fs.realpathSync(path.join(root, 'build/release-evidence'));
const relative = path.relative(evidenceRoot, fixture);
if (!relative || relative.startsWith('..') || path.isAbsolute(relative)) throw Error('Use a disposable server below build/release-evidence.');
const mode = process.argv.includes('--counterstrike') ? 'counterstrike' : process.argv.includes('--mobile-radar') ? 'mobileradar' : process.argv.includes('--scheduled-strike') ? 'scheduledstrike' : process.argv.includes('--highway-convoy') ? 'highwayconvoy' : process.argv.includes('--custom-crew') ? 'customcrew' : process.argv.includes('--convoy') ? 'convoy' : process.argv.includes('--cas') ? 'cas' : process.argv.includes('--cap') ? 'cap' : 'legacy';
const reopenOnly = process.argv.includes('--reopen-only');
const heapMiB = Number(process.env.RDP_FIXTURE_HEAP_MIB || 1536);
if (!Number.isInteger(heapMiB) || heapMiB < 1024 || heapMiB > 4096) throw Error('Fixture heap must be 1024-4096 MiB.');
const java = path.resolve(process.env.RDP_FIXTURE_JAVA || path.join(root, '../jdk-1.8.0/bin/java.exe'));
const launcherName = process.env.RDP_FIXTURE_FORGE || 'forge-1.12.2-14.23.5.2847-universal.jar';
if (!/^forge-1\.12\.2-14\.23\.5\.\d+-universal\.jar$/.test(launcherName)) throw Error('Use a named Forge 1.12.2 launcher in the disposable server.');
const launcher = path.join(fixture, launcherName);
if (!fs.existsSync(launcher)) throw Error(`Missing disposable Forge launcher: ${launcherName}`);
const properties = fs.readFileSync(path.join(fixture, 'server.properties'), 'utf8');
const world = /^level-name=(.+)$/m.exec(properties)?.[1].trim();
if (!world || !/^Air-Defense-Acceptance-[\w-]+$/.test(world)) throw Error('An explicit Air-Defense-Acceptance-* disposable save is required.');
if (!reopenOnly && fs.existsSync(path.join(fixture, world))) throw Error('Initial acceptance requires a fresh disposable save.');
if (reopenOnly && !fs.existsSync(path.join(fixture, world))) throw Error('Reopen requires an existing acceptance save.');
if (mode === 'highwayconvoy' && !/^level-type=lostcities\s*$/mi.test(properties)) throw Error('Generated-highway acceptance requires the native lostcities world type.');
if (mode === 'customcrew' && /^spawn-npcs=false\s*$/m.test(properties)) {
    const propertiesPath = path.join(fixture, 'server.properties');
    const backup = propertiesPath + '.before-custom-crew';
    if (!fs.existsSync(backup)) fs.writeFileSync(backup, properties, {flag: 'wx'});
    // Vanilla WorldServer removes INpc entities every tick when this dedicated-server flag is false.
    fs.writeFileSync(propertiesPath, properties.replace(/^spawn-npcs=false\s*$/m, 'spawn-npcs=true'));
}
// The fixture's native vehicles must use the same authored roster/pad authority as a real site.
const sitesPath = path.join(fixture, 'config/rdp-military-core/v3/recurrent-complex-sites.json');
if (mode === 'legacy' && !reopenOnly) {
    const original = fs.readFileSync(sitesPath, 'utf8');
    const backup = sitesPath + '.before-legacy-fixture';
    if (!fs.existsSync(backup)) fs.writeFileSync(backup, original, {flag: 'wx'});
    const sites = JSON.parse(original);
    sites.registeredRosters = (sites.registeredRosters || []).filter(row => row.facility !== 'rpuc_forward_base');
    sites.registeredRosters.push({id: 'legacy_defense_fixture', faction: 'rdp:rduc', facility: 'rpuc_forward_base',
        dimensions: [0], autonomy: 'LOCAL', wartech: [
            {id: 'tor', type: 'TOR_M1', offset: [12, 1, 16], facing: 'south', existingName: 'Fixture Tor'},
            {id: 'pantsir', type: 'PANTSIR_S2', offset: [28, 1, 16], facing: 'south', existingName: 'Fixture Pantsir'},
            {id: 'radar', type: 'RADAR_TRUCK', offset: [44, 1, 16], facing: 'south', existingName: 'Fixture Radar'}],
        defense: {network: 'fixture', territoryRadius: 96, linkRange: 256, pads: ['tor', 'pantsir', 'radar']}});
    fs.writeFileSync(sitesPath, JSON.stringify(sites, null, 2) + '\n');
}
const stamp = new Date().toISOString().replace(/[:.]/g, '-');
const candidate = path.join(fixture, 'mods/rdp-military-core-1.0.0.jar');
const hash = file => createHash('sha256').update(fs.readFileSync(file)).digest('hex');
const candidateSha256 = hash(candidate);
const fixtureJar = path.join(fixture, 'mods/rdp-military-core-1.0.0-air-defense-fixture.jar');
const fixtureSha256 = hash(fixtureJar);
const assertions = mode === 'counterstrike'
    ? ['[counterstrike-fixture] PASS native satellite tracking, coverage loss and finite counterstrike flight', '[counterstrike-fixture] PASS process-restart same evidence, native impact and no duplicate counterstrike']
    : mode === 'mobileradar'
    ? ['[mobile-radar-fixture] PASS native movement degradation, power gate and interrupted spinup', '[mobile-radar-fixture] PASS process-restart same radar, finite power and remaining spinup']
    : mode === 'scheduledstrike'
    ? ['[scheduled-strike-fixture] PASS zero-duration native missile retains reservation in flight', '[scheduled-strike-fixture] PASS process-restart same missile, observed impact and no replay']
    : mode === 'legacy'
    ? ['[legacy-defense] PASS Tor/Pantsir/Patriot native release and crew HOLD', '[legacy-defense] PASS process-restart legacy identity, finite ammunition and no duplication']
    : mode === 'convoy' || mode === 'highwayconvoy' ? ['[convoy-fixture] PASS native composite movement, obstacle hold and finite interrupted cargo', '[convoy-fixture] PASS process-restart composite identity, native arrival and exactly-once cargo']
    : mode === 'cas' || mode === 'customcrew' ? ['[cas-fixture] PASS native CAS flight, finite release, return and career recovery', '[cas-fixture] PASS process-restart CAS airframe, ammunition and career reconciliation']
    : ['[air-defense-fixture] PASS native CAP launch, AA missile release, finite debit, reservation, crew HOLD', '[air-defense-fixture] PASS process-restart CAP reconciliation'];

async function replay(reopen) {
    if (hash(candidate) !== candidateSha256) throw Error('Candidate changed during acceptance.');
    if (hash(fixtureJar) !== fixtureSha256) throw Error('Fixture archive changed during acceptance.');
    const logPath = path.join(fixture, `air-defense-${mode}-${stamp}-${reopen ? 'reopen' : 'initial'}.log`);
    const log = fs.createWriteStream(logPath, {flags: 'wx'});
    const args = ['-Xms256m', `-Xmx${heapMiB}m`, '-XX:+UseSerialGC', '-XX:ActiveProcessorCount=2', '-XX:TieredStopAtLevel=1', '-Drdp.airDefense.fixture=true'];
    if (mode === 'legacy') args.push('-Drdp.airDefense.fixtureLegacy=true');
    if (mode === 'counterstrike') args.push('-Drdp.airDefense.fixtureTracking=true');
    if (mode === 'counterstrike' && reopen) args.push('-Drdp.airDefense.fixtureTrackingResume=true');
    if (mode === 'mobileradar') args.push('-Drdp.airDefense.fixtureRadar=true');
    if (mode === 'mobileradar' && reopen) args.push('-Drdp.airDefense.fixtureRadarResume=true');
    if (mode === 'scheduledstrike') args.push('-Drdp.airDefense.fixtureStrike=true');
    if (mode === 'scheduledstrike' && reopen) args.push('-Drdp.airDefense.fixtureStrikeResume=true');
    if (mode === 'cas' || mode === 'customcrew') args.push('-Drdp.airDefense.fixtureCas=true');
    if (mode === 'customcrew') args.push('-Drdp.airDefense.fixtureCustomCrew=true');
    if (mode === 'convoy' || mode === 'highwayconvoy') args.push('-Drdp.airDefense.fixtureConvoy=true');
    if (mode === 'highwayconvoy') args.push('-Drdp.airDefense.fixtureHighway=true');
    if (reopen) args.push(mode === 'legacy' ? '-Drdp.airDefense.fixtureLegacyResume=true' : mode === 'convoy' || mode === 'highwayconvoy' ? '-Drdp.airDefense.fixtureConvoyResume=true' : mode === 'cas' || mode === 'customcrew' ? '-Drdp.airDefense.fixtureCasResume=true' : '-Drdp.airDefense.fixtureResume=true');
    args.push('-jar', launcher, 'nogui');
    const child = spawn(java, args, {cwd: fixture, windowsHide: true});
    let ended = false, passed = false, highwayProof = mode !== 'highwayconvoy', configuration = false, failed = false, exitCode, error;
    const closed = new Promise(resolve => {
        child.on('error', failure => { error = failure; });
        child.on('close', code => { ended = true; exitCode = code; resolve(); });
    });
    child.stdin.on('error', () => {});
    for (const pipe of [child.stdout, child.stderr]) createInterface({input: pipe}).on('line', line => {
        log.write(line + '\n');
        if (/Loaded military configuration [0-9a-f]{64}/i.test(line)) configuration = true;
        if (line.includes(assertions[reopen ? 1 : 0])) passed = true;
        if (line.includes(reopen ? '[highway-fixture] PASS same generated highway remains navigable after restart' : '[highway-fixture] PASS native generated highway metadata, physical deck and no chunk generation')) highwayProof = true;
        if (/\[air-defense-fixture\] FAIL|Military site or faction configuration rejected|MixinApplyError|InvalidInjectionException/.test(line)) failed = true;
        if (/\[(legacy-defense|air-defense-fixture|cas-fixture|convoy-fixture|highway-fixture|scheduled-strike-fixture|mobile-radar-fixture|counterstrike-fixture)\]/.test(line)) console.log(line);
    });
    const deadline = Date.now() + 480000;
    while (!ended && Date.now() < deadline) await sleep(500);
    if (!ended) {
        child.stdin.write('stop\n');
        await Promise.race([closed, sleep(15000)]);
        if (!ended) { child.kill(); await closed; }
        error = Error('Native fixture exceeded eight minutes.');
    }
    await new Promise(resolve => log.end(resolve));
    if (error || failed || !passed || !highwayProof || !configuration || exitCode !== 0)
        throw Error(`Native ${mode} ${reopen ? 'reopen' : 'initial'} failed (exit=${exitCode}, assertion=${passed}, configuration=${configuration}): ${error || logPath}`);
    return {reopen, exitCode, logPath};
}
(async () => {
    const runs = reopenOnly ? [await replay(true)] : [await replay(false), await replay(true)];
    const scope = mode === 'counterstrike' ? 'Disposable reduced dedicated server; native satellite/radar fusion, coverage loss, finite counterstrike launch and impact across restart'
        : mode === 'mobileradar' ? 'Disposable reduced dedicated server; controlled native radar displacement, power and cold spinup only'
        : mode === 'highwayconvoy' ? 'Disposable reduced dedicated server; generated highway, native convoy movement, cargo and cold recovery only'
        : 'Disposable reduced dedicated server; native release and restart assertions only';
    const report = {mode, world, candidateSha256, fixtureSha256, heapMiB, launcher: launcherName, launcherSha256: hash(launcher), sitesSha256: hash(sitesPath), scope, runs};
    const reportPath = path.join(fixture, `air-defense-${mode}-${stamp}-evidence.json`);
    fs.writeFileSync(reportPath, JSON.stringify(report, null, 2), {flag: 'wx'});
    console.log(`PASS native ${mode} acceptance: ${reportPath}`);
})().catch(error => { console.error(error.message); process.exitCode = 1; });
