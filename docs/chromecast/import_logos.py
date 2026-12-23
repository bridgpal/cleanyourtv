"""Copy only the 17 matching Projectivy 1.1.9 logos from a local pack."""
import argparse
import hashlib
import json
from pathlib import Path
from zipfile import ZipFile

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("pack", type=Path)
parser.add_argument("output", type=Path)
args = parser.parse_args()
logos = json.loads(Path(__file__).with_name("logos.json").read_text())
wanted = {digest: package for package, digest in logos.items()}
found = {}
with ZipFile(args.pack) as pack:
    for entry in pack.infolist():
        if entry.filename.endswith(".png") and entry.file_size <= 100_000:
            data = pack.read(entry)
            name = wanted.get(hashlib.sha256(data).hexdigest())
            if name:
                found[name] = data
if found.keys() != logos.keys():
    parser.error("Expected Projectivy Icon Pack 1.1.9. Missing " + ", ".join(sorted(logos.keys() - found.keys())))
args.output.mkdir(parents=True, exist_ok=False)
for package, data in found.items():
    (args.output / (package + ".png")).write_bytes(data)
