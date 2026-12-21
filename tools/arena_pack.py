#!/usr/bin/env python3
"""RECODEX arena portability, offline only. No external Python dependencies."""
import argparse, hashlib, json, os, re, shutil, stat, tempfile, zipfile
from pathlib import Path, PurePosixPath

MAX_BYTES = 2 * 1024**3
MAX_FILES = 50_000
ID = re.compile(r"[a-z0-9][a-z0-9_-]{0,23}\Z")
PLUGIN = Path("plugins/RECODEX_BedWars/arenas")

def identifier(s):
    if not ID.fullmatch(s):
        raise ValueError("ID invalido")
    return s

def allowed(name):
    p = PurePosixPath(name)
    if p.is_absolute() or "\\" in name or "\x00" in name or any(x in ("", ".", "..") for x in name.split("/")):
        return False
    return name in ("arena.yml", "manifest.json", "world/level.dat") or (
        len(p.parts) == 3 and p.parts[0] == "world" and p.parts[1] in ("region", "poi", "entities")
        and re.fullmatch(r"r\.-?\d+\.-?\d+\.mca", p.name) is not None
    )

def no_links(path, root):
    cur = path
    while cur != root:
        if cur.is_symlink():
            raise ValueError(f"Enlace simbolico no permitido: {cur}")
        cur = cur.parent

def digest(path):
    h = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(1024*1024), b""):
            h.update(chunk)
    return h.hexdigest()

def pack(server, id_, out):
    server = Path(server).resolve(); id_ = identifier(id_); out = Path(out)
    cfg = server/PLUGIN/(id_+".yml"); world = server/("rx_"+id_)
    if (server/PLUGIN/(id_+".journal")).exists():
        raise ValueError("Journal pendiente. Recupera arena antes de empacar.")
    if out.exists():
        raise FileExistsError(out)
    files = {"arena.yml":cfg, "world/level.dat":world/"level.dat"}
    for section in ("region", "poi", "entities"):
        folder=world/section
        if folder.exists():
            if folder.is_symlink(): raise ValueError("Enlace simbolico")
            for path in folder.iterdir():
                key=f"world/{section}/{path.name}"
                if allowed(key): files[key]=path
    if len(files)>MAX_FILES: raise ValueError("Demasiados archivos")
    total=0
    for name,path in files.items():
        no_links(path,server)
        if not path.is_file(): raise ValueError(f"Falta {path}")
        total+=path.stat().st_size
    if total>MAX_BYTES: raise ValueError("Limite 2 GiB")
    manifest={"schema":1,"arena":id_,"files":{n:digest(p) for n,p in files.items()}}
    out.parent.mkdir(parents=True,exist_ok=True)
    with tempfile.NamedTemporaryFile(prefix=".rxpack-",dir=out.parent,delete=False) as f: tmp=Path(f.name)
    try:
        with zipfile.ZipFile(tmp,"w",zipfile.ZIP_DEFLATED,compresslevel=4) as z:
            z.writestr("manifest.json",json.dumps(manifest,sort_keys=True))
            for n,p in files.items(): z.write(p,n)
        if out.exists(): raise FileExistsError(out)
        os.replace(tmp,out)
    finally:
        if tmp.exists():tmp.unlink()
    return total

def unpack(server, id_, archive):
    server=Path(server).resolve();id_=identifier(id_);archive=Path(archive)
    target=server/("rx_"+id_);cfg=server/PLUGIN/(id_+".yml")
    no_links(target,server);no_links(cfg,server)
    if target.exists() or cfg.exists() or (cfg.parent/(id_+".journal")).exists():raise FileExistsError("Destino ocupado")
    with zipfile.ZipFile(archive) as z:
        infos=z.infolist()
        if len(infos)>MAX_FILES+1 or sum(i.file_size for i in infos)>MAX_BYTES+16*1024**2:raise ValueError("Limite ZIP")
        names=[i.filename for i in infos]
        if len(set(names))!=len(names):raise ValueError("Nombres duplicados")
        for i in infos:
            if not allowed(i.filename) or stat.S_ISLNK(i.external_attr>>16) or i.is_dir():raise ValueError("Entrada invalida: "+i.filename)
        if not {"manifest.json","arena.yml","world/level.dat"}.issubset(names):raise ValueError("Pack incompleto")
        if z.getinfo("manifest.json").file_size>16*1024**2 or z.getinfo("arena.yml").file_size>1024**2:raise ValueError("Metadatos demasiado grandes")
        manifest=json.loads(z.read("manifest.json")); hashes=manifest.get("files")
        if manifest.get("schema")!=1 or not isinstance(hashes,dict) or set(hashes)!=set(names)-{"manifest.json"}:raise ValueError("Manifest incompatible")
        server.mkdir(parents=True,exist_ok=True)
        with tempfile.TemporaryDirectory(prefix=".rx-stage-",dir=server) as d:
            stage=Path(d)
            for name,expected in hashes.items():
                if not isinstance(expected,str) or not re.fullmatch("[0-9a-f]{64}",expected):raise ValueError("SHA256 invalido")
                dest=stage/name;dest.parent.mkdir(parents=True,exist_ok=True)
                h=hashlib.sha256()
                with z.open(name) as src,dest.open("xb") as dst:
                    for piece in iter(lambda:src.read(1024*1024),b""):
                        dst.write(piece);h.update(piece)
                if h.hexdigest()!=expected:raise ValueError("Integridad: "+name)
            # Import as draft; validate in Studio before publishing.
            text=(stage/"arena.yml").read_text("utf-8")
            if re.search(r"(?m)^published:",text):text=re.sub(r"(?m)^published:.*$","published: false",text)
            else:text+="\npublished: false\n"
            (stage/"arena.yml").write_text(text,encoding="utf-8")
            cfg.parent.mkdir(parents=True,exist_ok=True)
            if target.exists() or cfg.exists():raise FileExistsError("Destino ocupado")
            os.rename(stage/"world",target)
            try:os.rename(stage/"arena.yml",cfg)
            except Exception:
                os.rename(target,stage/"world")
                raise
    return target

def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument("action",choices=["pack","unpack"]);p.add_argument("--server",required=True);p.add_argument("--id",required=True);p.add_argument("--file",required=True)
    p.add_argument("--offline",action="store_true",help="Confirma que el servidor esta completamente apagado")
    a=p.parse_args()
    if not a.offline:p.error("Apaga el servidor y confirma --offline")
    try: print(pack(a.server,a.id,a.file) if a.action=="pack" else unpack(a.server,a.id,a.file))
    except (OSError,ValueError,KeyError,zipfile.BadZipFile,RuntimeError) as exc:p.exit(1,f"ERROR: {exc}\n")
if __name__=="__main__":main()
