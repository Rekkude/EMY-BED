package io.recodex.bedwars.studio;

import io.recodex.bedwars.platform.studio.MapImporter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Unit tests for MapImporter (anti Zip-Slip, zip-bomb, level.dat, stripping player data). */
public final class MapImporterTest {
    private static int assertions;

    private static void check(boolean cond, String msg) {
        assertions++;
        if (!cond) throw new AssertionError("FAIL: " + msg);
    }

    public static void main(String[] args) throws IOException {
        Path tmp = Files.createTempDirectory("emy_map_importer_test");
        try {
            // 1. validateEntryPath rejects Zip-Slip & absolute paths
            boolean rejectedDotDot = false;
            try { MapImporter.validateEntryPath("../evil.txt"); } catch (IllegalArgumentException e) { rejectedDotDot = true; }
            check(rejectedDotDot, "rejects ../ path traversal");

            boolean rejectedAbs = false;
            try { MapImporter.validateEntryPath("/etc/passwd"); } catch (IllegalArgumentException e) { rejectedAbs = true; }
            check(rejectedAbs, "rejects leading / absolute path");

            boolean rejectedDrive = false;
            try { MapImporter.validateEntryPath("C:\\Windows\\system32\\cmd.exe"); } catch (IllegalArgumentException e) { rejectedDrive = true; }
            check(rejectedDrive, "rejects Windows drive absolute path");

            check(MapImporter.validateEntryPath("region/r.0.0.mca").equals("region/r.0.0.mca"), "allows valid relative entry");

            // 2. safeArenaId sanitization
            check(MapImporter.safeArenaId("My Map! v2.zip").equals("my_map_v2"), "safeArenaId sanitizes names");
            check(MapImporter.safeArenaId("___").equals("mapa_import"), "safeArenaId fallback on empty");

            // 3. ensureImportsDir creates README_IMPORTS.txt
            Path imports = tmp.resolve("imports");
            MapImporter.ensureImportsDir(imports);
            check(Files.isRegularFile(imports.resolve("README_IMPORTS.txt")), "README_IMPORTS.txt created");

            // 4. Root-level valid zip strips uid.dat, session.lock, playerdata/, advancements/, stats/
            Path rootZip = imports.resolve("arena_root.zip");
            try (ZipOutputStream zos = new ZipOutputStream(Files.newOutputStream(rootZip))) {
                writeZipEntry(zos, "level.dat", "LEVEL");
                writeZipEntry(zos, "region/r.0.0.mca", "REGIONDATA");
                writeZipEntry(zos, "uid.dat", "OLD_UID");
                writeZipEntry(zos, "session.lock", "LOCK");
                writeZipEntry(zos, "playerdata/abc.dat", "SECRET");
                writeZipEntry(zos, "advancements/abc.json", "{}");
                writeZipEntry(zos, "stats/abc.json", "{}");
            }
            Path outRoot = tmp.resolve("templates/arena_root");
            MapImporter.ImportResult r1 = MapImporter.importZip(rootZip, outRoot, 1024 * 1024, 100);
            check(r1.ok, "root zip imports cleanly: " + r1.message);
            check(Files.exists(outRoot.resolve("level.dat")), "level.dat copied");
            check(Files.exists(outRoot.resolve("region/r.0.0.mca")), "region file copied");
            check(!Files.exists(outRoot.resolve("uid.dat")), "uid.dat stripped");
            check(!Files.exists(outRoot.resolve("session.lock")), "session.lock stripped");
            check(!Files.exists(outRoot.resolve("playerdata")), "playerdata/ stripped");
            check(!Files.exists(outRoot.resolve("advancements")), "advancements/ stripped");
            check(!Files.exists(outRoot.resolve("stats")), "stats/ stripped");

            // 5. 1-level nested folder zip works
            Path nestedZip = imports.resolve("nested_map.zip");
            try (ZipOutputStream zos = new ZipOutputStream(Files.newOutputStream(nestedZip))) {
                writeZipEntry(zos, "MyWorld/level.dat", "LEVEL");
                writeZipEntry(zos, "MyWorld/region/r.0.0.mca", "R0");
                writeZipEntry(zos, "MyWorld/playerdata/x.dat", "X");
            }
            Path outNested = tmp.resolve("templates/nested_map");
            MapImporter.ImportResult r2 = MapImporter.importZip(nestedZip, outNested, 1024 * 1024, 100);
            check(r2.ok, "1-level nested zip imports cleanly");
            check(Files.exists(outNested.resolve("level.dat")), "nested level.dat unwrapped to root");
            check(!Files.exists(outNested.resolve("playerdata")), "nested playerdata stripped");

            // 6. Zip missing level.dat rejected
            Path noLevelZip = imports.resolve("bad_no_level.zip");
            try (ZipOutputStream zos = new ZipOutputStream(Files.newOutputStream(noLevelZip))) {
                writeZipEntry(zos, "foo.txt", "hello");
            }
            MapImporter.ImportResult r3 = MapImporter.importZip(noLevelZip, tmp.resolve("templates/bad"), 1024 * 1024, 100);
            check(!r3.ok, "zip without level.dat rejected");

            // 7. Anti Zip-Slip inside actual zip archive
            Path slipZip = imports.resolve("slip.zip");
            try (ZipOutputStream zos = new ZipOutputStream(Files.newOutputStream(slipZip))) {
                writeZipEntry(zos, "level.dat", "L");
                writeZipEntry(zos, "../escape.txt", "PWNED");
            }
            MapImporter.ImportResult r4 = MapImporter.importZip(slipZip, tmp.resolve("templates/slip"), 1024 * 1024, 100);
            check(!r4.ok, "zip containing ../ entry rejected");

            // 8. Anti zip-bomb (byte limit & entry count limit)
            MapImporter.ImportResult r5 = MapImporter.importZip(rootZip, tmp.resolve("templates/bomb_bytes"), 5L, 100);
            check(!r5.ok, "zip-bomb byte limit enforced");
            MapImporter.ImportResult r6 = MapImporter.importZip(rootZip, tmp.resolve("templates/bomb_entries"), 1024 * 1024, 2);
            check(!r6.ok, "zip-bomb entry limit enforced");

            // 9. listCandidates detects valid vs invalid zips
            List<MapImporter.Candidate> cands = MapImporter.listCandidates(imports);
            check(cands.size() == 4, "lists 4 zip candidates");
            check(cands.stream().anyMatch(c -> c.name.equals("arena_root.zip") && c.hasLevelDat), "candidate reports hasLevelDat=true");
            check(cands.stream().anyMatch(c -> c.name.equals("bad_no_level.zip") && !c.hasLevelDat), "candidate reports hasLevelDat=false");

            // 10. backupAndReplace rotates .bak
            Path edited = tmp.resolve("edited");
            Files.createDirectories(edited);
            Files.write(edited.resolve("level.dat"), "NEW_LEVEL".getBytes(StandardCharsets.UTF_8));
            MapImporter.backupAndReplace(outRoot, edited);
            check(Files.exists(tmp.resolve("templates/arena_root.bak/level.dat")), ".bak backup created");
            check(new String(Files.readAllBytes(outRoot.resolve("level.dat")), StandardCharsets.UTF_8).equals("NEW_LEVEL"), "new template installed");

            System.out.println("PASS MapImporterTest " + assertions + " assertions");
        } finally {
            MapImporter.deleteRecursively(tmp);
        }
    }

    private static void writeZipEntry(ZipOutputStream zos, String name, String content) throws IOException {
        ZipEntry e = new ZipEntry(name);
        zos.putNextEntry(e);
        zos.write(content.getBytes(StandardCharsets.UTF_8));
        zos.closeEntry();
    }
}
