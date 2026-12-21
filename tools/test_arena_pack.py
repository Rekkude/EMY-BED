import hashlib,json,sys,tempfile,unittest,zipfile
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parent))
from arena_pack import pack,unpack,PLUGIN

class PackTests(unittest.TestCase):
    def setUp(self):
        self.tmp=tempfile.TemporaryDirectory();self.root=Path(self.tmp.name);self.src=self.root/"src";self.dst=self.root/"dst";self.out=self.root/"island.rxpack"
        p=self.src/PLUGIN;p.mkdir(parents=True);(p/"demo.yml").write_text("schema: 1\npublished: true\n")
        world=self.src/"rx_demo";(world/"region").mkdir(parents=True);(world/"level.dat").write_bytes(b"fixture");(world/"region/r.0.0.mca").write_bytes(b"region");(world/"uid.dat").write_bytes(b"excluded")
    def tearDown(self):self.tmp.cleanup()
    def test_roundtrip(self):
        pack(self.src,"demo",self.out);unpack(self.dst,"copy",self.out)
        self.assertEqual((self.dst/"rx_copy/region/r.0.0.mca").read_bytes(),b"region")
        self.assertIn("published: false",(self.dst/PLUGIN/"copy.yml").read_text())
        self.assertFalse((self.dst/"rx_copy/uid.dat").exists())
    def test_no_overwrite(self):
        pack(self.src,"demo",self.out);unpack(self.dst,"copy",self.out)
        with self.assertRaises(FileExistsError):unpack(self.dst,"copy",self.out)
    def test_journal(self):
        (self.src/PLUGIN/"demo.journal").touch()
        with self.assertRaises(ValueError):pack(self.src,"demo",self.out)
    def test_path_traversal(self):
        with zipfile.ZipFile(self.out,"w") as z:z.writestr("../bad","bad")
        with self.assertRaises(ValueError):unpack(self.dst,"copy",self.out)
        self.assertFalse((self.root/"bad").exists())
    def test_bad_checksum(self):
        with zipfile.ZipFile(self.out,"w") as z:
            z.writestr("arena.yml","schema: 1");z.writestr("world/level.dat","bad")
            z.writestr("manifest.json",json.dumps({"schema":1,"files":{"arena.yml":"a"*64,"world/level.dat":"b"*64}}))
        with self.assertRaises(ValueError):unpack(self.dst,"copy",self.out)
    def test_bad_id(self):
        with self.assertRaises(ValueError):pack(self.src,"../../x",self.out)

if __name__=="__main__":unittest.main()
