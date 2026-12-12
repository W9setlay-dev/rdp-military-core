// Control-plane verification only. Requires an explicitly staged disposable server.
const {spawn} = require('node:child_process');
const {createInterface} = require('node:readline');
const {createWriteStream, existsSync, readFileSync, writeFileSync} = require('node:fs');
const {resolve, join} = require('node:path');
const {createHash} = require('node:crypto');
const {setTimeout: sleep} = require('node:timers/promises');
const fixture = resolve(process.argv[2] || 'build/release-evidence/faction-harness');
const reopenOnly = process.argv.includes('--reopen-only');
const java = process.env.RDP_FIXTURE_JAVA || resolve(__dirname, '../../jdk-1.8.0/bin/java.exe');
const launcher = join(fixture, 'forge-1.12.2-14.23.5.2847-universal.jar');
const world = join(fixture, 'Harness-Creative');
if (!existsSync(launcher) || !existsSync(java)) throw Error('Stage a disposable fixture and Java 8 JDK first.');
if (!readFileSync(join(fixture, 'server.properties'), 'utf8').includes('level-name=Harness-Creative'))
    throw Error('Refusing a fixture without the dedicated Harness-Creative save.');
if (!reopenOnly && existsSync(world)) throw Error('Use a fresh fixture directory or --reopen-only for a retained fixture.');
if (reopenOnly && !existsSync(world)) throw Error('A cold-reopen replay requires an existing disposable fixture save.');
const label = new Date().toISOString().replace(/[:.]/g, '-');

async function replay(reopen) {
    const name = reopen ? 'reopen' : 'initial';
    const logPath = join(fixture, `harness-${label}-${name}.log`);
    const log = createWriteStream(logPath, {flags: 'wx'});
    const args = ['-Xmx2048m', '-XX:+UseSerialGC', '-Drdp.harness.fixture=true'];
    if (reopen) args.push('-Drdp.harness.reopen=true');
    args.push('-jar', launcher, 'nogui');
    const child = spawn(java, args, {cwd: fixture, windowsHide: true});
    let passed = false, failed = false, configurationLoaded = false, ended = false, exitCode, failure;
    const pass = reopen ? '[harness-fixture] REOPEN_PASS' : '[harness-fixture] INITIAL_PASS';
    const closed = new Promise(ok => {
        child.on('error', error => { failure = error; });
        child.on('close', code => { ended = true; exitCode = code; ok(); });
    });
    child.stdin.on('error', () => {});
    for (const pipe of [child.stdout, child.stderr]) createInterface({input: pipe}).on('line', line => {
        log.write(line + '\n');
        if (/Loaded military configuration [0-9a-f]{64}/.test(line)) configurationLoaded = true;
        if (line.includes('Military site or faction configuration rejected')) { failed = true; console.error(line); }
        if (line.includes(pass)) { passed = true; console.log(line); }
        if (line.includes('[harness-fixture] FAIL')) { failed = true; console.error(line); }
    });
    const deadline = Date.now() + 300000;
    while (!ended && Date.now() < deadline) await sleep(250);
    if (!ended) {
        child.stdin.write('stop\n');
        await Promise.race([closed, sleep(30000)]);
        if (!ended) { child.kill(); await closed; }
        failure = Error('Fixture exceeded its five-minute deadline.');
    }
    await new Promise(ok => log.end(ok));
    if (failure || failed || !passed || !configurationLoaded || exitCode !== 0)
        throw Error(`${name} failed (exit ${exitCode}): ${failure || 'missing successful assertion or failed fixture'}. Inspect ${logPath}`);
    return {name, exitCode, logPath, assertion: pass};
}

(async () => {
    const results = reopenOnly ? [await replay(true)] : [await replay(false), await replay(true)];
    const candidate = join(fixture, 'mods/rdp-military-core-1.0.0.jar');
    const report = {scope: 'reduced Forge control plane; no native combat, real client or full Lab acceptance',
        candidateSha256: createHash('sha256').update(readFileSync(candidate)).digest('hex'), results};
    const path = join(fixture, `harness-${label}-evidence.json`);
    writeFileSync(path, JSON.stringify(report, null, 2), {flag: 'wx'});
    console.log('PASS ' + (reopenOnly ? 'cold-reopen' : 'initial and cold-reopen') + ' control-plane replay. Evidence: ' + path);
})().catch(error => { console.error(error.message); process.exitCode = 1; });
