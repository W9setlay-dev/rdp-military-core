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
const mode = process.argv.includes('--cap') ? 'cap' : 'legacy';
const reopenOnly = process.argv.includes('--reopen-only');
const java = path.resolve(process.env.RDP_FIXTURE_JAVA || path.join(root, '../jdk-1.8.0/bin/java.exe'));
const launcher = path.join(fixture, 'forge-1.12.2-14.23.5.2847-universal.jar');
const properties = fs.readFileSync(path.join(fixture, 'server.properties'), 'utf8');
const world = /^level-name=(.+)$/m.exec(properties)?.[1].trim();
if (!world || !/^Air-Defense-Acceptance-[\w-]+$/.test(world)) throw Error('An explicit Air-Defense-Acceptance-* disposable save is required.');
if (!reopenOnly && fs.existsSync(path.join(fixture, world))) throw Error('Initial acceptance requires a fresh disposable save.');
if (reopenOnly && !fs.existsSync(path.join(fixture, world))) throw Error('Reopen requires an existing acceptance save.');
const stamp = new Date().toISOString().replace(/[:.]/g, '-');
const candidate = path.join(fixture, 'mods/rdp-military-core-1.0.0.jar');
const hash = file => createHash('sha256').update(fs.readFileSync(file)).digest('hex');
const candidateSha256 = hash(candidate);
const assertions = mode === 'legacy'
    ? ['[legacy-defense] PASS Tor/Pantsir/Patriot native release and crew HOLD', '[legacy-defense] PASS process-restart legacy identity, finite ammunition and no duplication']
    : ['[air-defense-fixture] PASS native CAP launch, AA missile release, finite debit, reservation, crew HOLD', '[air-defense-fixture] PASS process-restart CAP reconciliation'];

async function replay(reopen) {
    if (hash(candidate) !== candidateSha256) throw Error('Candidate changed during acceptance.');
    const logPath = path.join(fixture, `air-defense-${mode}-${stamp}-${reopen ? 'reopen' : 'initial'}.log`);
    const log = fs.createWriteStream(logPath, {flags: 'wx'});
    const args = ['-Xms256m', '-Xmx1536m', '-XX:+UseSerialGC', '-XX:ActiveProcessorCount=2', '-XX:TieredStopAtLevel=1', '-Drdp.airDefense.fixture=true'];
    if (mode === 'legacy') args.push('-Drdp.airDefense.fixtureLegacy=true');
    if (reopen) args.push(mode === 'legacy' ? '-Drdp.airDefense.fixtureLegacyResume=true' : '-Drdp.airDefense.fixtureResume=true');
    args.push('-jar', launcher, 'nogui');
    const child = spawn(java, args, {cwd: fixture, windowsHide: true});
    let ended = false, passed = false, configuration = false, failed = false, exitCode, error;
    const closed = new Promise(resolve => {
        child.on('error', failure => { error = failure; });
        child.on('close', code => { ended = true; exitCode = code; resolve(); });
    });
    child.stdin.on('error', () => {});
    for (const pipe of [child.stdout, child.stderr]) createInterface({input: pipe}).on('line', line => {
        log.write(line + '\n');
        if (/Loaded military configuration [0-9a-f]{64}/i.test(line)) configuration = true;
        if (line.includes(assertions[reopen ? 1 : 0])) passed = true;
        if (/\[air-defense-fixture\] FAIL|Military site or faction configuration rejected|MixinApplyError|InvalidInjectionException/.test(line)) failed = true;
        if (/\[(legacy-defense|air-defense-fixture)\]/.test(line)) console.log(line);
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
    if (error || failed || !passed || !configuration || exitCode !== 0)
        throw Error(`Native ${mode} ${reopen ? 'reopen' : 'initial'} failed (exit=${exitCode}, assertion=${passed}, configuration=${configuration}): ${error || logPath}`);
    return {reopen, exitCode, logPath};
}
(async () => {
    const runs = reopenOnly ? [await replay(true)] : [await replay(false), await replay(true)];
    const report = {mode, world, candidateSha256, scope: 'Disposable reduced dedicated server; native release and restart assertions only', runs};
    const reportPath = path.join(fixture, `air-defense-${mode}-${stamp}-evidence.json`);
    fs.writeFileSync(reportPath, JSON.stringify(report, null, 2), {flag: 'wx'});
    console.log(`PASS native ${mode} acceptance: ${reportPath}`);
})().catch(error => { console.error(error.message); process.exitCode = 1; });
