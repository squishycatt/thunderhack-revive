"""Check the Fabric metadata, mixins and module classes inside a release JAR."""
import json
from pathlib import Path
import re
import sys
import zipfile

root = Path(__file__).resolve().parents[1]
manager = root / 'src/main/java/thunder/hack/core/manager/client/ModuleManager.java'
modules = set(re.findall(r'^\s*public static (?:final )?\w+ \w+\s*=\s*new (\w+)\(', manager.read_text(), re.M))
with zipfile.ZipFile(sys.argv[1]) as jar:
    bad = jar.testzip()
    if bad:
        sys.exit(f'Corrupt member {bad}')
    files = set(jar.namelist())
    meta = json.loads(jar.read('fabric.mod.json'))
    if meta['depends']['minecraft'] != '26.2':
        sys.exit('Unexpected Minecraft version')
    classes = {Path(p).stem for p in files if p.startswith('thunder/hack/features/') and p.endswith('.class')}
    missing = modules - classes
    required = [meta['accessWidener'], 'thunder/hack/gui/clickui/ClickGUI.class']
    for config in meta['mixins']:
        data = json.loads(jar.read(config))
        for name in data['client'] + data.get('mixins', []):
            required.append((data['package'] + '.' + name).replace('.', '/') + '.class')
    for entry in meta['entrypoints']['client']:
        required.append(entry.replace('.', '/') + '.class')
    missing.update(set(required) - files)
    if missing:
        sys.exit(f'Missing {sorted(missing)}')
    print(meta['version'], len(modules), 'registered module classes present')
