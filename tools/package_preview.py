"""Build a source-linked Windows preview ZIP. Never includes server binaries or worlds."""
import argparse
import hashlib
import json
from pathlib import Path
import re
import subprocess
import sys
import zipfile

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0,str(ROOT/"tools"))
from build import source_digest

PROBE_PATTERN = re.compile(r'(^|/)classic-probe(\.jar)?$|probe(\.jar)?$', re.IGNORECASE)
def is_probe(name):
    return bool(PROBE_PATTERN.search(name.replace('\\','/')))

def assemble(output):
    version = re.search(r'^version: (.+)$', (ROOT/'src/main/resources/plugin.yml').read_text(), re.M)[1]
    commit = subprocess.check_output(['git','rev-parse','HEAD'], cwd=ROOT, text=True).strip()
    dirty = subprocess.check_output(['git','diff','HEAD','--','src','tools/build.py'], cwd=ROOT, text=True)
    if dirty: raise RuntimeError('Commit production/build changes before packaging')
    build = json.loads((ROOT/'dist/BUILD-MANIFEST.json').read_text())
    if build['source_digest'] != source_digest() or build['version'] != version:
        raise RuntimeError('Stale artifacts: rebuild from current sources')
    files = {}
    hashes = {}
    for api in ('1.21.4', '1.8.8'):
        path = ROOT/'dist'/f'EMY-BED-{version}-MC-{api}.jar'
        data = path.read_bytes()
        if hashlib.sha256(data).hexdigest() != build['artifacts'].get(path.name):
            raise RuntimeError('Artifact does not match build manifest')
        with zipfile.ZipFile(path) as jar:
            if jar.testzip() or any(name.startswith(('qa/','org/bukkit/')) or is_probe(name) for name in jar.namelist()):
                raise RuntimeError('Invalid distributable JAR')
        name = f'EMY-BED-dev-{commit[:7]}-MC-{api}.jar'
        files['artifacts/'+name] = data
        hashes[name] = hashlib.sha256(data).hexdigest()
    for path in sorted((ROOT/'tools/preview').iterdir()):
        if path.is_file() and not is_probe(path.name): files[path.name] = path.read_bytes()
    for source, target in [('LICENSE','LICENSE'), ('docs/PREVIEW-TEST.md','QUICKSTART.md'),
                           ('docs/QA-V03-CLASSIC.md','evidence/QA.md'), ('docs/PREVIEW-GATE.md','evidence/GATE.md'),
                           ('src/main/resources/config.yml','examples/config.yml')]:
        files[target] = (ROOT/source).read_bytes()
    files['manifest.json'] = (json.dumps({'version':version,'commit':commit,'artifacts':hashes,
        'modern':'Purpur/Paper 1.21.4; see evidence for exact tested builds',
        'legacy':'compile only; no runtime certification; modern physical arenas unavailable'},indent=2)+'\n').encode()
    files['SHA256SUMS.txt'] = ''.join(f'{hashlib.sha256(data).hexdigest()}  {name}\n' for name,data in sorted(files.items())).encode()
    output = Path(output)
    output.parent.mkdir(parents=True,exist_ok=True)
    if output.exists(): raise FileExistsError(output)
    with zipfile.ZipFile(output,'w',zipfile.ZIP_DEFLATED,compresslevel=9) as archive:
        for name,data in sorted(files.items()):
            entry=zipfile.ZipInfo(name,(2026,12,20,0,0,0));entry.compress_type=zipfile.ZIP_DEFLATED
            archive.writestr(entry,data)
    checksum = hashlib.sha256(output.read_bytes()).hexdigest()
    output.with_suffix(output.suffix+'.sha256').write_text(checksum+'  '+output.name+'\n')
    print(f'{output}: {len(files)} files; SHA-256 {checksum}')
    return files

if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--output',required=True)
    assemble(parser.parse_args().output)
