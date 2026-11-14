from pathlib import Path
import json, re, sys

ROOT=Path(__file__).resolve().parents[1]/'config'/'rdp-military-core'
errors=[]; D={}
for p in ROOT.rglob('*.json'):
    try:
        data=json.loads(p.read_text(encoding='utf-8'))
        if not isinstance(data,dict): raise ValueError('root is not object')
        if data.get('schemaVersion')!=2: raise ValueError('schemaVersion must equal 2')
        D[str(p.relative_to(ROOT)).replace('\\','/')]=data
    except Exception as ex: errors.append(f'{p.name}: {ex}')

for f in ['core.json','factions.json','relationships.json','ownership.json','facilities.json',
          'structures.json','entity_bindings.json','vehicles.json','detection.json',
          'responses.json','economy.json','missions.json','operations.json',
          'progression.json','integrations.json','monitoring.json']:
    if f not in D: errors.append(f'missing config {f}')

def unique(items,where):
    out=set()
    for obj in items:
        key=obj.get('id')
        if not isinstance(key,str) or not re.fullmatch(r'[a-z][a-z0-9_]*',key):
            errors.append(f'{where} invalid id {key!r}')
        if key in out: errors.append(f'{where} duplicate id {key!r}')
        out.add(key)
    return out

factions=unique(D.get('factions.json',{}).get('factions',[]),'factions')
site_types=unique(D.get('facilities.json',{}).get('siteArchetypes',[]),'facilities')
spawn_groups=unique(D.get('entity_bindings.json',{}).get('spawnGroups',[]),'spawnGroups')
bindings=unique(D.get('entity_bindings.json',{}).get('bindings',[]),'entityBindings')
operations=unique(D.get('operations.json',{}).get('operationTemplates',[]),'operations')
unique(D.get('missions.json',{}).get('missionDefinitions',[]),'missions')
unique(D.get('vehicles.json',{}).get('assetProfiles',[]),'vehicles')
for row in D.get('factions.json',{}).get('factions',[]):
    if row['id'] in row.get('aliases',[]): errors.append('self alias '+row['id'])
aliases=[v for row in D.get('factions.json',{}).get('factions',[]) for v in row.get('aliases',[])]
if len(aliases)!=len(set(aliases)): errors.append('duplicate alias')
for r in D.get('relationships.json',{}).get('initialBilateralRelations',[]):
    if r.get('a') not in factions or r.get('b') not in factions: errors.append('relation unknown faction')
    if r.get('a')==r.get('b'): errors.append('self relation')
    if not -100<=r.get('score',999)<=100: errors.append('bad relation score')
for row in D.get('facilities.json',{}).get('siteArchetypes',[]):
    if row.get('faction') not in factions: errors.append(f"facility owner missing: {row.get('id')}")
for row in D.get('structures.json',{}).get('bindings',[]):
    if row.get('ownerFaction') not in factions: errors.append('structure owner missing')
    if row.get('siteArchetype') not in site_types: errors.append('structure site archetype missing')
    if row.get('spawnGroup') not in spawn_groups: errors.append('structure spawn group missing')
    if row.get('enabled') and not row.get('marker') and not row.get('templateId'):
        errors.append('enabled structure needs verified marker or ID')
for row in D.get('entity_bindings.json',{}).get('spawnGroups',[]):
    if row.get('faction') not in factions: errors.append('spawn group faction missing')
    if row.get('bindingId') not in bindings: errors.append('spawn group binding missing')
for row in D.get('entity_bindings.json',{}).get('bindings',[]):
    if row.get('enabled') and not (row.get('registryEntityId') or row.get('templateName')):
        errors.append('enabled entity binding without verified target')
for row in D.get('vehicles.json',{}).get('assetProfiles',[]):
    if row.get('enabled') and not row.get('nativeEntityId'):
        errors.append('enabled vehicle binding without native ID')
    if set(row.get('spawnAtSites',[]))-site_types:
        errors.append('vehicle has unknown site archetype')
for row in D.get('responses.json',{}).get('policies',[]):
    if row.get('faction') not in factions: errors.append('response faction missing')
for row in D.get('operations.json',{}).get('operationTemplates',[]):
    if row.get('owner') not in factions: errors.append('operation owner missing')
    if set(row.get('spawnGroups',[]))-spawn_groups: errors.append('operation has missing spawn group')
    if len(row.get('phases',[]))!=len(set(row.get('phases',[]))): errors.append('duplicate operation phase')
for row in D.get('missions.json',{}).get('missionDefinitions',[]):
    if row.get('owner') not in factions: errors.append('mission owner missing')
    if len(row.get('objectives',[]))!=len(set(row.get('objectives',[]))): errors.append('duplicate mission step')
seen=set()
for name,data in D.items():
    if name.startswith('events/'):
        if data.get('id') in seen: errors.append('duplicate event id: '+str(data.get('id')))
        seen.add(data.get('id'))
        if data.get('operationTemplate') not in operations: errors.append(f'{name} operation missing')
        if data.get('conditions',{}).get('faction') not in factions: errors.append(f'{name} faction missing')
if not any(name.startswith('events/') for name in D): errors.append('no event files')

if errors:
    print('\n'.join('ERROR: '+e for e in errors)); sys.exit(1)
print(f'PASS: {len(D)} config JSON files; {len(factions)} factions; {len(site_types)} archetypes; '
      f'{len(operations)} operations; {len(seen)} events. Syntax and static cross references only.')
