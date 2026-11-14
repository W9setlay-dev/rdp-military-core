import importlib.util
import json
import shutil
import tempfile
import unittest
from pathlib import Path

BASE = Path(__file__).resolve().parents[1]
spec = importlib.util.spec_from_file_location('checker', BASE / 'tools' / 'validate_reference_config.py')
checker = importlib.util.module_from_spec(spec)
spec.loader.exec_module(checker)
CONFIG = BASE / 'config' / 'rdp-military-core' / 'v3' / 'ai'

class ValidateConfigTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.dir = Path(self.temp.name)
        for src in CONFIG.glob('*.json'):
            shutil.copy2(src, self.dir / src.name)

    def tearDown(self): self.temp.cleanup()

    def update(self, file, mutate):
        p = self.dir / file
        obj=json.loads(p.read_text(encoding='utf-8'))
        mutate(obj)
        p.write_text(json.dumps(obj, indent=2), encoding='utf-8')

    def invalid(self):
        with self.assertRaises(checker.InvalidConfig): checker.validate(self.dir)

    def test_valid(self):
        result = checker.validate(self.dir)
        self.assertEqual(result['result'], 'PASS')
        self.assertFalse(result['runtime_verified'])

    def test_duplicate_keys_rejected(self):
        (self.dir/'performance.json').write_text('{"schema":"performance","schema":"performance"}')
        self.invalid()

    def test_unknown_faction_rejected(self):
        self.update('sites.json', lambda x: x['profiles'][0].update(defaultFaction='invented_faction'))
        self.invalid()

    def test_enabled_native_op_without_adapter_rejected(self):
        self.update('operations.json', lambda x: x['definitions'][-1].update(enabled=True))
        self.invalid()

    def test_enabled_event_disabled_operation_rejected(self):
        self.update('events.json', lambda x: x['events'][-1].update(enabled=True))
        self.invalid()

    def test_unapproved_class_enrollment_rejected(self):
        self.update('entity_enrollment.json', lambda x: x.update(noAutoEnrollByClass=False))
        self.invalid()

    def test_enabled_enrollment_without_provenance_rejected(self):
        self.update('entity_enrollment.json', lambda x: x['rules'][0].update(enable=True))
        self.invalid()

    def test_learning_out_of_bounds_rejected(self):
        self.update('learning.json', lambda x: x['policies'][0].update(baseline=50))
        self.invalid()

    def test_unwritten_structure_template_rejected(self):
        self.update('construction.json', lambda x: x['templates'][0].update(enabled=True))
        self.invalid()

    def test_infinite_respawn_rejected(self):
        self.update('events.json', lambda x: x['events'][0].update(noUnlimitedRespawn=False))
        self.invalid()

    def test_global_chunk_force_load_rejected(self):
        self.update('performance.json', lambda x: x.update(forceLoadChunks=True))
        self.invalid()

    def test_medicine_infinite_rejected(self):
        self.update('medical.json', lambda x: x.update(finiteSupply=False))
        self.invalid()

if __name__ == '__main__': unittest.main()
