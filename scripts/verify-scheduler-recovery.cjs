// Run initial and separate-JVM scheduler recovery in an explicitly disposable server.
const {spawn} = require('node:child_process');
const {createInterface} = require('node:readline');
const {createWriteStream, existsSync, readFileSync, readdirSync, writeFileSync} = require('node:fs');
const {resolve, join} = require('node:path');
const {createHash} = require('node:crypto');
const {setTimeout: sleep} = require('node:timers/promises');
const fixture = resolve(process.argv[2] || 'build/release-evidence/war-foundation-20261213');
const reopenOnly = process.argv.includes('--reopen-only');
const warfare = process.argv.includes('--warfare');
const fixtureName = warfare ? 'warfare' : 'scheduler';
const java = process.env.RDP_FIXTURE_JAVA || resolve(__dirname, '../../jdk-1.8.0/bin/java.exe');
const launcher = join(fixture, 'forge-1.12.2-14.23.5.2847-universal.jar');
if (!existsSync(launcher) || !existsSync(java)) throw Error('Stage a disposable Forge server and Java 8 first.');
if (!readFileSync(join(fixture, 'server.properties'), 'utf8').includes('level-name=Harness-Creative'))
    throw Error('Expected the dedicated Harness-Creative disposable save.');
if (!reopenOnly && existsSync(join(fixture, 'Harness-Creative'))) throw Error('A fresh disposable directory is required.');
if (reopenOnly && !existsSync(join(fixture, 'Harness-Creative'))) throw Error('Cold reopen requires an existing disposable save.');
const label = new Date().toISOString().replace(/[:.]/g, '-');

async function replay(reopen) {
    const name = reopen ? 'reopen' : 'initial';
    const logPath = join(fixture, `${fixtureName}-${label}-${name}.log`);
    const log = createWriteStream(logPath, {flags: 'wx'});
    const args = [`-Xmx${process.env.RDP_FIXTURE_HEAP || '1280m'}`, '-XX:+UseSerialGC', `-Drdp.${fixtureName}.fixture=true`];
    if (reopen) args.push(`-Drdp.${fixtureName}.reopen=true`);
    args.push('-jar', launcher, 'nogui');
    const child = spawn(java, args, {cwd: fixture, windowsHide: true});
    let passed = false, failed = false, configured = false, ended = false, exitCode, failure;
    const marker = `[${fixtureName}-fixture] ${reopen ? 'REOPEN_PASS' : 'INITIAL_PASS'}`;
    const closed = new Promise(ok => {
        child.on('error', error => { failure = error; });
        child.on('close', code => { ended = true; exitCode = code; ok(); });
    });
    child.stdin.on('error', () => {});
    for (const pipe of [child.stdout, child.stderr]) createInterface({input: pipe}).on('line', line => {
        log.write(line + '\n');
        if (/Loaded military configuration [0-9a-f]{64}/.test(line)) configured = true;
        if (line.includes('Military site or faction configuration rejected')) failed = true;
        if (line.includes(marker)) { passed = true; console.log(line); }
        if (line.includes(`[${fixtureName}-fixture] FAIL`)) { failed = true; console.error(line); }
    });
    const deadline = Date.now() + 300000;
    while (!ended && Date.now() < deadline) await sleep(250);
    if (!ended) {
        child.stdin.write('stop\n');
        await Promise.race([closed, sleep(30000)]);
        if (!ended) { child.kill(); await closed; }
        failure = Error('Five-minute fixture deadline exceeded.');
    }
    await new Promise(ok => log.end(ok));
    if (failure || failed || !passed || !configured || exitCode !== 0)
        throw Error(`${name} failed (exit ${exitCode}). Inspect ${logPath}. ${failure || ''}`);
    return {name, exitCode, logPath, assertion: marker};
}

(async () => {
    const results = reopenOnly ? [await replay(true)] : [await replay(false), await replay(true)];
    const candidate = join(fixture, 'mods/rdp-military-core-1.0.0.jar');
    const report = {scope: warfare ? 'reduced Forge physical terrain, finite stock, policy and career recovery; full native combat acceptance remains open'
        : 'reduced Forge scheduler recovery and escalation migration; native gameplay acceptance remains open',
        candidateSha256: createHash('sha256').update(readFileSync(candidate)).digest('hex'),
        archives: readdirSync(join(fixture, 'mods')).filter(name => name.endsWith('.jar')).map(name => ({name,
            sha256: createHash('sha256').update(readFileSync(join(fixture, 'mods', name))).digest('hex')})), results};
    const path = join(fixture, `${fixtureName}-${label}-evidence.json`);
    writeFileSync(path, JSON.stringify(report, null, 2));
    console.log(path);
})().catch(error => { console.error(error); process.exitCode = 1; });
