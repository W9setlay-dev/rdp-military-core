#!/usr/bin/env python3
"""Strict static checker for RDP Military Core V3 AI *reference* configuration.
This is not the Java runtime config loader and does not verify native mod compatibility.
"""
import argparse
import json
import math
from pathlib import Path

REQUIRED = {
    'manifest': 'manifest.json',
    'factions': 'factions.json',
    'entity_enrollment': 'entity_enrollment.json',
    'actor_ai': 'actor_ai.json',
    'squads': 'squads.json',
    'sites': 'sites.json',
    'learning': 'learning.json',
    'medical': 'medical.json',
    'construction': 'construction.json',
    'native_capabilities': 'native_capabilities.json',
    'operations': 'operations.json',
    'events': 'events.json',
    'performance': 'performance.json',
    'profiles': 'profiles.json',
}

class InvalidConfig(ValueError):
    pass


def strict_object(pairs):
    out = {}
    for key, value in pairs:
        if key in out:
            raise InvalidConfig('duplicate JSON property: ' + key)
        out[key] = value
    return out


def require(test, message):
    if not test:
        raise InvalidConfig(message)


def unique_ids(items, context):
    ids = []
    for row in items:
        require(isinstance(row, dict) and isinstance(row.get('id'), str) and row['id'], f'{context}: missing id')
        ids.append(row['id'])
    require(len(ids) == len(set(ids)), f'{context}: duplicate id')
    return set(ids)


def nonnegative_number(value, context):
    require(isinstance(value, (int, float)) and not isinstance(value, bool)
            and math.isfinite(value) and value >= 0, f'{context}: expected finite nonnegative number')


def validate(root):
    root = Path(root)
    data = {}
    for key, filename in REQUIRED.items():
        path = root / filename
        require(path.is_file(), 'missing file ' + str(path))
        try:
            obj = json.loads(path.read_text(encoding='utf-8'), object_pairs_hook=strict_object,
                             parse_constant=lambda x: (_ for _ in ()).throw(InvalidConfig('invalid number: ' + x)))
        except (json.JSONDecodeError, UnicodeError) as e:
            raise InvalidConfig(f'{filename}: {e}') from e
        require(isinstance(obj, dict) and obj.get('schema') == key if key != 'manifest' else
                isinstance(obj, dict) and obj.get('schema') == 'rdp.military.ai.v3.reference',
                f'{filename}: invalid schema')
        data[key] = obj
    m = data['manifest']
    require(m.get('schemaVersion') == 1 and m.get('referenceOnly') is True,
            'manifest: example profile must be marked referenceOnly')
    factions = data['factions']; faction_ids = unique_ids(factions['factions'], 'factions')
    ai_ids = unique_ids(data['actor_ai']['profiles'], 'actor_ai')
    squad_ids = unique_ids(data['squads']['profiles'], 'squads')
    site_ids = unique_ids(data['sites']['profiles'], 'sites')
    operation_ids = unique_ids(data['operations']['definitions'], 'operations')
    native_ids = unique_ids(data['native_capabilities']['capabilities'], 'native_capabilities')
    event_ids = unique_ids(data['events']['events'], 'events')
    profile_ids = unique_ids(data['profiles']['profiles'], 'profiles')
    construction_ids = unique_ids(data['construction']['templates'], 'construction')
    learning_ids = unique_ids(data['learning']['policies'], 'learning')
    require(len(construction_ids) > 0 and len(learning_ids) > 0 and len(event_ids) > 0, 'missing sample definitions')
    require(m['defaultProfile'] in profile_ids and set(m['profiles']) <= profile_ids, 'manifest: invalid profile refs')
    require(factions.get('defaultUnknownFaction') == 'unaffiliated', 'default unknown entities must be unaffiliated')
    for row in factions['factions']:
        require(row['aiProfile'] in {'organized_survivor','fragmented_group','civilian_enclave'}, 'invalid faction aiProfile')
        require(row['rosterProfile'] in squad_ids, 'faction rosterProfile does not exist: '+row['id'])
        require(row['resourcesFinite'] is True, 'faction must have finite resources')
    aliases = [a for row in factions['factions'] for a in row.get('aliases', [])]
    require(len(aliases) == len(set(aliases)) and not (set(aliases) & faction_ids), 'ambiguous faction aliases')
    for row in factions['startingDiplomacy']:
        require(row['a'] in faction_ids and row['b'] in faction_ids and row['a'] != row['b'], 'invalid diplomacy refs')
    enrollment = data['entity_enrollment']
    require(enrollment.get('defaultPolicy') == 'UNAFFILIATED' and enrollment.get('noAutoEnrollByClass') is True,
            'class-wide enrollment is not allowed')
    unique_ids(enrollment['rules'], 'entity_enrollment.rules')
    for rule in enrollment['rules']:
        require(rule['factionId'] in faction_ids, 'enrollment: faction unknown')
        require(rule['aiProfile'] in ai_ids, 'enrollment: AI profile unknown')
        require(rule['provenance'] in enrollment['allowedProvenance'], 'enrollment: invalid provenance')
        require(rule['enable'] is False or (rule.get('registryId') and
                (not rule.get('requiresTemplateId') or rule.get('templateId'))),
                'enrollment: enabled rule lacks evidence/template or registry ID')
    for row in data['squads']['profiles']:
        nonnegative_number(row['softCapacity'], 'squad softCapacity')
        nonnegative_number(row['hardCapacity'], 'squad hardCapacity')
        require(row['hardCapacity'] >= row['softCapacity'], 'squad hard cap below soft cap')
        require(sum(row['memberRoles'].values()) <= row['hardCapacity'], 'squad roles exceed hard capacity')
        for key, value in row['supplyBudget'].items(): nonnegative_number(value, 'squad supply '+key)
    for row in data['sites']['profiles']:
        require(row['defaultFaction'] in faction_ids and row['squadProfile'] in squad_ids, 'invalid site refs')
        require(row['worldgenClaim'] == 'POST_COMMIT_RECEIPT_ONLY', 'site claim must require receipt')
        require(row['canCollapse'] is True, 'sites must remain vulnerable')
    for row in data['learning']['policies']:
        for key in ('min', 'max', 'baseline', 'delta'): nonnegative_number(row[key], 'learning '+key)
        require(row['min'] <= row['baseline'] <= row['max'] and row['delta'] > 0, 'learning weight bounds')
    require(data['learning']['algorithm'] == 'BOUNDED_EXPLAINABLE_POLICY_WEIGHTS', 'learning must be bounded')
    require(data['medical']['finiteSupply'] and not data['medical']['autoImmunity'], 'medical stock must be finite')
    require(data['medical']['nativeInfectionSource'] == 'SRP_ONLY', 'SRP must own infection')
    native = {r['id']: r for r in data['native_capabilities']['capabilities']}
    for row in data['construction']['templates']:
        require(set(row['siteProfiles']) <= site_ids, 'construction invalid site profile')
        require(not row['enabled'] or row['authoredTemplateId'], 'enabled construction missing authored template')
        nonnegative_number(row['resourceCost'], 'construction cost')
    ops = {r['id']: r for r in data['operations']['definitions']}
    for row in ops.values():
        nonnegative_number(row['maxConcurrent'], 'operations maxConcurrent')
        nonnegative_number(row['durationTicks'], 'operations durationTicks')
        for k, v in row['resourceCosts'].items(): nonnegative_number(v, 'operations cost '+k)
        require(row['stages'][0] == 'PROPOSED' and row['stages'][-1] == 'ARCHIVED', 'operation invalid start/end')
        if row['capabilityId'] is not None:
            require(row['capabilityId'] in native, 'operation native capability not defined')
            require(not row['enabled'] or native[row['capabilityId']]['enabled'],
                    'native operation enabled without verified capability')
    for row in data['events']['events']:
        require(row['operationId'] in operation_ids, 'event references unknown operation')
        require(not row['enabled'] or ops[row['operationId']]['enabled'], 'enabled event targets disabled operation')
        nonnegative_number(row['cooldownTicks'], 'event cooldown')
        require(row['noUnlimitedRespawn'] is True, 'event cannot have unlimited spawns')
    perf = data['performance']
    for field in ('aiBudgetMillisPerTick','maxNativeActorsPerDimension','maxNativeVehiclesPerDimension',
                  'maxMaterializationsPerTick','evaluationIntervalTicks','journalFlushIntervalTicks'):
        nonnegative_number(perf[field], 'performance.'+field)
        require(perf[field] > 0, 'performance budget must be positive: '+field)
    require(perf['forceLoadChunks'] is False and perf['noMainThreadDiskIO'] is True,
            'unsafe performance default')
    return {'result': 'PASS', 'files': len(REQUIRED), 'factions': len(faction_ids), 'ai_profiles': len(ai_ids),
            'squad_profiles': len(squad_ids), 'site_profiles': len(site_ids), 'operations': len(operation_ids),
            'events': len(event_ids), 'native_capabilities': len(native_ids), 'native_enabled': sum(bool(x['enabled']) for x in native.values()),
            'reference_only': True, 'runtime_verified': False}


def main():
    ap=argparse.ArgumentParser()
    ap.add_argument('root', type=Path, help='folder containing manifest.json and all other AI example JSONs')
    ap.add_argument('--json', action='store_true', help='print JSON report')
    args=ap.parse_args()
    try:
        report=validate(args.root)
    except (InvalidConfig, KeyError, TypeError, ValueError) as e:
        if args.json: print(json.dumps({'result':'FAIL','error':str(e)}))
        else: print('FAIL:',e)
        raise SystemExit(1)
    if args.json: print(json.dumps(report, indent=2))
    else: print('PASS:', report)

if __name__ == '__main__': main()
