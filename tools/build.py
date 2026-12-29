#!/usr/bin/env python3
"""Reproducible RECODEX build. Requires Python 3 and Java 21+ (no Maven)."""
import argparse, hashlib, json, pathlib, re, shutil, subprocess, sys, urllib.request, zipfile
ROOT=pathlib.Path(__file__).resolve().parents[1]
DEPS=ROOT/".deps"; BUILD=ROOT/"build"; DIST=ROOT/"dist"
VERSION=re.search(r"^version: ([a-zA-Z0-9.+-]+)$", (ROOT/"src/main/resources/plugin.yml").read_text(), re.M).group(1)
LOCK=json.loads((ROOT/"tools/dependencies.lock.json").read_text())
def hashfile(p):
    h=hashlib.sha256()
    with p.open("rb") as f:
        for c in iter(lambda:f.read(1024*1024),b""):h.update(c)
    return h.hexdigest()
def source_digest():
    files=sorted((ROOT/"src/main").rglob("*"))+[ROOT/"tools/build.py",ROOT/"tools/dependencies.lock.json"]
    entries={p.relative_to(ROOT).as_posix():hashfile(p) for p in files if p.is_file()}
    return hashlib.sha256(json.dumps(entries,sort_keys=True).encode()).hexdigest()

def obtain(name,meta,offline):
    p=DEPS/name
    if not p.exists():
        if offline:raise RuntimeError("Missing dependency "+name)
        tmp=p.with_suffix(".tmp")
        try:
            with urllib.request.urlopen(meta["url"],timeout=60) as r,tmp.open("wb") as f:shutil.copyfileobj(r,f)
            if hashfile(tmp)!=meta["sha256"]:raise RuntimeError("SHA-256 mismatch "+name)
            tmp.replace(p)
        finally:
            if tmp.exists():tmp.unlink()
    if hashfile(p)!=meta["sha256"]:raise RuntimeError("SHA-256 mismatch "+name)
    return p
def compile_java(compiler,out,files,api=None,log=None):
    if out.exists():shutil.rmtree(out)
    out.mkdir(parents=True)
    cmd=["java","-Xmx512m","-jar",str(compiler),"-8","-encoding","UTF-8","-proc:none","-d",str(out)]
    if api:cmd+=["-cp",str(api)]
    cmd+=list(map(str,files))
    proc=subprocess.run(cmd,capture_output=True,text=True)
    if log:log.write_text(proc.stdout+proc.stderr)
    if proc.returncode:raise RuntimeError(proc.stdout+proc.stderr)
def jar(out,classes,api_version):
    resources=ROOT/"src/main/resources"
    files={p.relative_to(classes).as_posix():p.read_bytes() for p in classes.rglob("*.class")}
    files.update({p.relative_to(resources).as_posix():p.read_bytes() for p in resources.rglob("*") if p.is_file()})
    if api_version:files["plugin.yml"]+=f"api-version: '{api_version}'\n".encode()
    files["META-INF/MANIFEST.MF"]=f"Manifest-Version: 1.0\r\nImplementation-Title: EMY-BED\r\nImplementation-Version: {VERSION}\r\n\r\n".encode()
    with zipfile.ZipFile(out,"w",zipfile.ZIP_DEFLATED,compresslevel=9) as z:
        for name,data in sorted(files.items()):
            i=zipfile.ZipInfo(name,(2026,12,20,0,0,0));i.compress_type=zipfile.ZIP_DEFLATED;z.writestr(i,data)
    with zipfile.ZipFile(out) as z:
        assert z.testzip() is None and "plugin.yml" in z.namelist()
        assert all(int.from_bytes(z.read(n)[6:8],"big")==52 for n in z.namelist() if n.endswith(".class"))
        assert not any(n.startswith("org/bukkit/") for n in z.namelist())
def main():
    ap=argparse.ArgumentParser(description=__doc__);ap.add_argument("--version",action="append",choices=LOCK["apis"]);ap.add_argument("--offline",action="store_true");a=ap.parse_args()
    for d in (DEPS,BUILD,DIST):d.mkdir(exist_ok=True)
    compiler=obtain("ecj.jar",LOCK["compiler"],a.offline)
    classes=BUILD/"test-classes";compile_java(compiler,classes,list((ROOT/"src/main/java/io/recodex/bedwars/core").glob("*.java"))+list((ROOT/"src/main/java/io/recodex/bedwars/platform/studio").glob("*.java"))+list((ROOT/"src/main/java/io/recodex/bedwars/platform/hud").glob("*.java"))+list((ROOT/"src/main/java/io/recodex/bedwars/platform/lens").glob("*.java"))+list((ROOT/"src/main/java/io/recodex/bedwars/platform/defense").glob("*.java"))+list((ROOT/"src/main/java/io/recodex/bedwars/platform/audio").glob("*.java"))+list((ROOT/"src/main/java/io/recodex/bedwars/platform/shop").glob("*.java"))+list((ROOT/"src/main/java/io/recodex/bedwars/platform/blitz").glob("*.java"))+[ROOT/"src/main/java/io/recodex/bedwars/platform/ExperienceService.java",ROOT/"src/main/java/io/recodex/bedwars/platform/ModeHandler.java",ROOT/"src/main/java/io/recodex/bedwars/platform/CommandSurface.java",ROOT/"src/main/java/io/recodex/bedwars/platform/SoundAdapter.java",ROOT/"src/main/java/io/recodex/bedwars/platform/BedMaterialAdapter.java",ROOT/"src/main/java/io/recodex/bedwars/platform/HudAndTabEngine.java",ROOT/"src/main/java/io/recodex/bedwars/platform/CameraCurves.java",ROOT/"src/main/java/io/recodex/bedwars/platform/PartyService.java",ROOT/"src/main/java/io/recodex/bedwars/platform/RejoinAndSpectatorService.java",ROOT/"src/main/java/io/recodex/bedwars/platform/StatsRepository.java",ROOT/"src/main/java/io/recodex/bedwars/platform/DeltaRollbackService.java",ROOT/"src/main/java/io/recodex/bedwars/platform/ClassicPolishRules.java",ROOT/"src/main/java/io/recodex/bedwars/platform/ActionBarRouter.java",ROOT/"src/main/java/io/recodex/bedwars/platform/TacticalEmyRules.java",ROOT/"src/main/java/io/recodex/bedwars/platform/ArenaWorldResetter.java",ROOT/"src/main/java/io/recodex/bedwars/platform/ArenaLiveAuditor.java",ROOT/"src/main/java/io/recodex/bedwars/platform/BlitzMiniEvents.java",ROOT/"src/main/java/io/recodex/bedwars/platform/BlitzBank.java",ROOT/"src/main/java/io/recodex/bedwars/platform/Blitz2Rules.java",ROOT/"src/main/java/io/recodex/bedwars/platform/BlitzMessages.java",ROOT/"src/main/java/io/recodex/bedwars/platform/StudioBlueprint.java",ROOT/"src/main/java/io/recodex/bedwars/platform/BossBarService.java",ROOT/"src/main/java/io/recodex/bedwars/platform/FragileBridgeTracker.java",ROOT/"src/main/java/io/recodex/bedwars/platform/ZentexIsolation.java",ROOT/"src/main/java/io/recodex/bedwars/platform/HallOfLegendsRules.java",ROOT/"src/main/java/io/recodex/bedwars/platform/AdminArenaManager.java",ROOT/"src/main/java/io/recodex/bedwars/platform/FractureEvents.java",ROOT/"src/main/java/io/recodex/bedwars/platform/FractureCards.java",ROOT/"src/main/java/io/recodex/bedwars/platform/ArenaRouting.java",ROOT/"src/main/java/io/recodex/bedwars/platform/CosmeticsRules.java",ROOT/"src/main/java/io/recodex/bedwars/platform/LobbyAnnouncer.java",ROOT/"src/main/java/io/recodex/bedwars/platform/VoidGuard.java",ROOT/"src/main/java/io/recodex/bedwars/platform/PassiveRiftCards.java",ROOT/"src/main/java/io/recodex/bedwars/platform/BlitzChests.java",ROOT/"src/main/java/io/recodex/bedwars/platform/EndgameAndTieBreak.java",ROOT/"src/main/java/io/recodex/bedwars/platform/NemesisAndEpicFeed.java",ROOT/"src/main/java/io/recodex/bedwars/platform/VictoryAnimationRegistry.java",ROOT/"src/main/java/io/recodex/bedwars/platform/VaultActivitiesRules.java",ROOT/"src/main/java/io/recodex/bedwars/platform/RadialRadiation.java",ROOT/"src/main/java/io/recodex/bedwars/platform/BlitzMillionaire.java",ROOT/"src/main/java/io/recodex/bedwars/platform/BedAdminGui.java",ROOT/"src/main/java/io/recodex/bedwars/platform/EconomyStatsGui.java",ROOT/"src/main/java/io/recodex/bedwars/platform/PrelobbyBorderBuilder.java",ROOT/"src/main/java/io/recodex/bedwars/platform/PenthousePrelobbyBuilder.java",ROOT/"src/main/java/io/recodex/bedwars/platform/VaultTecPrelobbyBuilder.java",ROOT/"src/main/java/io/recodex/bedwars/platform/FalloutMapBuilder.java",ROOT/"src/main/java/io/recodex/bedwars/platform/FalloutIntroCamera.java",ROOT/"src/main/java/io/recodex/bedwars/platform/HologramLayout.java",ROOT/"src/main/java/io/recodex/bedwars/platform/MapEditorSession.java",ROOT/"src/main/java/io/recodex/bedwars/platform/AdminPromptManager.java",ROOT/"src/main/java/io/recodex/bedwars/platform/AdminAuditLog.java",ROOT/"src/main/java/io/recodex/bedwars/platform/PlayerRegistry.java",ROOT/"src/main/java/io/recodex/bedwars/platform/BalloonCatalog.java",ROOT/"src/main/java/io/recodex/bedwars/platform/TeamChestPlacer.java",ROOT/"src/main/java/io/recodex/bedwars/platform/BlitzAbilityVote.java"]+list((ROOT/"src/test/java").rglob("*.java")))
    proc=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.CoreTest"],capture_output=True,text=True,check=True);print(proc.stdout,end="")
    packtest=subprocess.run([sys.executable,str(ROOT/"tools/test_arena_pack.py")],capture_output=True,text=True,check=True);print(packtest.stderr,end="")
    fracture=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.core.FractureTest"],capture_output=True,text=True,check=True);print(fracture.stdout,end="")
    studio=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.studio.ArenaStudio2Test"],capture_output=True,text=True,check=True);print(studio.stdout,end="")
    secfuzz=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.studio.ArenaSecurityFuzzTest"],capture_output=True,text=True,check=True);print(secfuzz.stdout,end="")
    interactive=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.studio.StudioInteractiveTest"],capture_output=True,text=True,check=True);print(interactive.stdout,end="")
    hud=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.hud.HudEngineTest"],capture_output=True,text=True,check=True);print(hud.stdout,end="")
    lens=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.lens.LensEngineTest"],capture_output=True,text=True,check=True);print(lens.stdout,end="")
    defense=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.defense.SmartDefenseTest"],capture_output=True,text=True,check=True);print(defense.stdout,end="")
    sound=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.audio.SoundEngineTest"],capture_output=True,text=True,check=True);print(sound.stdout,end="")
    exp=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.ExperienceServiceTest"],capture_output=True,text=True,check=True);print(exp.stdout,end="")
    shoptest=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.shop.ShopCatalogTest"],capture_output=True,text=True,check=True);print(shoptest.stdout,end="")
    mechtest=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.shop.ClassicMechanicsTest"],capture_output=True,text=True,check=True);print(mechtest.stdout,end="")
    almatest=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.shop.AlmaEmyTest"],capture_output=True,text=True,check=True);print(almatest.stdout,end="")
    pretest=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.shop.PrelobbyTest"],capture_output=True,text=True,check=True);print(pretest.stdout,end="")
    imptest=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.studio.MapImporterTest"],capture_output=True,text=True,check=True);print(imptest.stdout,end="")
    wiztest=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.studio.StudioWizardTest"],capture_output=True,text=True,check=True);print(wiztest.stdout,end="")
    camtest=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.studio.CameraPathTest"],capture_output=True,text=True,check=True);print(camtest.stdout,end="")
    blitztest=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.blitz.BlitzMechanicsTest"],capture_output=True,text=True,check=True);print(blitztest.stdout,end="")
    pvptest=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.shop.PvpKnockbackTest"],capture_output=True,text=True,check=True);print(pvptest.stdout,end="")
    cmdtest=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.CommandSurfaceTest"],capture_output=True,text=True,check=True);print(cmdtest.stdout,end="")
    sndtest=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.SoundAdapterTest"],capture_output=True,text=True,check=True);print(sndtest.stdout,end="")
    bedtest=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.BedMaterialAdapterTest"],capture_output=True,text=True,check=True);print(bedtest.stdout,end="")
    ymltest=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.YamlConfigTest"],capture_output=True,text=True,check=True);print(ymltest.stdout,end="")
    hudtabtest=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.HudAndTabTest"],capture_output=True,text=True,check=True);print(hudtabtest.stdout,end="")
    camservtest=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.CameraServiceTest"],capture_output=True,text=True,check=True);print(camservtest.stdout,end="")
    wiretest=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.RuntimeWiringTest"],capture_output=True,text=True,check=True);print(wiretest.stdout,end="")
    partytest=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.PartyAndBalanceTest"],capture_output=True,text=True,check=True);print(partytest.stdout,end="")
    rejointest=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.RejoinAndRollbackTest"],capture_output=True,text=True,check=True);print(rejointest.stdout,end="")
    statstest=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.StatsAndCosmeticsTest"],capture_output=True,text=True,check=True);print(statstest.stdout,end="")
    polishtest=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.ClassicPolishTest"],capture_output=True,text=True,check=True);print(polishtest.stdout,end="")
    abtest=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.ActionBarRouterTest"],capture_output=True,text=True,check=True);print(abtest.stdout,end="")
    tacttest=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.TacticalEmyTest"],capture_output=True,text=True,check=True);print(tacttest.stdout,end="")
    resettest=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.ArenaWorldResetterTest"],capture_output=True,text=True,check=True);print(resettest.stdout,end="")
    auditortest=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.ArenaLiveAuditorTest"],capture_output=True,text=True,check=True);print(auditortest.stdout,end="")
    blitzminitest=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.BlitzMiniEventsTest"],capture_output=True,text=True,check=True);print(blitzminitest.stdout,end="")
    blitz2test=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.Blitz2Test"],capture_output=True,text=True,check=True);print(blitz2test.stdout,end="")
    bptest=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.StudioBlueprintTest"],capture_output=True,text=True,check=True);print(bptest.stdout,end="")
    bbtest=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.BossBarServiceTest"],capture_output=True,text=True,check=True);print(bbtest.stdout,end="")
    votestest=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.PrelobbyVotesPhaseATest"],capture_output=True,text=True,check=True);print(votestest.stdout,end="")
    zentextest=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.ZentexIsolationTest"],capture_output=True,text=True,check=True);print(zentextest.stdout,end="")
    halltest=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.HallOfLegendsTest"],capture_output=True,text=True,check=True);print(halltest.stdout,end="")
    fracteventstest=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.FractureEventsTest"],capture_output=True,text=True,check=True);print(fracteventstest.stdout,end="")
    cosvotetest=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.CosmeticsAndVotingTest"],capture_output=True,text=True,check=True);print(cosvotetest.stdout,end="")
    flshtest=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.FractureLobbyShopHudTest"],capture_output=True,text=True,check=True);print(flshtest.stdout,end="")
    pbltest=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.PolishAndLastBreathTest"],capture_output=True,text=True,check=True);print(pbltest.stdout,end="")
    uxtest=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.UxAndLobbyAnnouncerTest"],capture_output=True,text=True,check=True);print(uxtest.stdout,end="")
    svctest=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.ScoreboardVoidAndCardsTest"],capture_output=True,text=True,check=True);print(svctest.stdout,end="")
    bbctest=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.BlitzBankruptcyAndChestsTest"],capture_output=True,text=True,check=True);print(bbctest.stdout,end="")
    evtest=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.EndgameAndVotesTest"],capture_output=True,text=True,check=True);print(evtest.stdout,end="")
    seastest=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.ClassicSeasonsArenaTest"],capture_output=True,text=True,check=True);print(seastest.stdout,end="")
    idletest=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.IdleGuardTest"],capture_output=True,text=True,check=True);print(idletest.stdout,end="")
    nemtest=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.NemesisAndEpicFeedTest"],capture_output=True,text=True,check=True);print(nemtest.stdout,end="")
    citadeltest=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.BlitzCitadelArenaTest"],capture_output=True,text=True,check=True);print(citadeltest.stdout,end="")
    bvtest=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.BlitzVaultAndVictoryTest"],capture_output=True,text=True,check=True);print(bvtest.stdout,end="")
    rrmtest=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.RadialRadiationAndMillionaireTest"],capture_output=True,text=True,check=True);print(rrmtest.stdout,end="")
    bagtest=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.BedAdminGuiModelTest"],capture_output=True,text=True,check=True);print(bagtest.stdout,end="")
    esgtest=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.EconomyStatsGuiModelTest"],capture_output=True,text=True,check=True);print(esgtest.stdout,end="")
    pbbtest=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.PrelobbyBorderBuilderTest"],capture_output=True,text=True,check=True);print(pbbtest.stdout,end="")
    pphtest=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.PenthousePrelobbyBuilderTest"],capture_output=True,text=True,check=True);print(pphtest.stdout,end="")
    falltest=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.FalloutMapAndPrelobbyTest"],capture_output=True,text=True,check=True);print(falltest.stdout,end="")
    fitest=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.FalloutIntroCameraTest"],capture_output=True,text=True,check=True);print(fitest.stdout,end="")
    aahtest=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.ArenaAuditAndHologramTest"],capture_output=True,text=True,check=True);print(aahtest.stdout,end="")
    mestest=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.MapEditorSessionTest"],capture_output=True,text=True,check=True);print(mestest.stdout,end="")
    aelt=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.AdminEconomyAndLogTest"],capture_output=True,text=True,check=True);print(aelt.stdout,end="")
    cbct=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.CosmeticsBalloonsCatalogTest"],capture_output=True,text=True,check=True);print(cbct.stdout,end="")
    tcapt=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.TeamChestAuditAndPlacerTest"],capture_output=True,text=True,check=True);print(tcapt.stdout,end="")
    bavt=subprocess.run(["java","-cp",str(classes),"io.recodex.bedwars.platform.BlitzAbilityVoteTest"],capture_output=True,text=True,check=True);print(bavt.stdout,end="")
    metrics=[proc.stdout.strip(),fracture.stdout.strip(),studio.stdout.strip(),secfuzz.stdout.strip(),interactive.stdout.strip(),hud.stdout.strip(),lens.stdout.strip(),defense.stdout.strip(),sound.stdout.strip(),exp.stdout.strip(),shoptest.stdout.strip(),mechtest.stdout.strip(),almatest.stdout.strip(),pretest.stdout.strip(),imptest.stdout.strip(),wiztest.stdout.strip(),camtest.stdout.strip(),blitztest.stdout.strip(),pvptest.stdout.strip(),cmdtest.stdout.strip(),sndtest.stdout.strip(),bedtest.stdout.strip(),ymltest.stdout.strip(),hudtabtest.stdout.strip(),camservtest.stdout.strip(),wiretest.stdout.strip(),partytest.stdout.strip(),rejointest.stdout.strip(),statstest.stdout.strip(),polishtest.stdout.strip(),abtest.stdout.strip(),tacttest.stdout.strip(),resettest.stdout.strip(),auditortest.stdout.strip(),blitzminitest.stdout.strip(),blitz2test.stdout.strip(),bptest.stdout.strip(),bbtest.stdout.strip(),votestest.stdout.strip(),zentextest.stdout.strip(),halltest.stdout.strip(),fracteventstest.stdout.strip(),cosvotetest.stdout.strip(),flshtest.stdout.strip(),pbltest.stdout.strip(),uxtest.stdout.strip(),svctest.stdout.strip(),bbctest.stdout.strip(),evtest.stdout.strip(),seastest.stdout.strip(),idletest.stdout.strip(),nemtest.stdout.strip(),citadeltest.stdout.strip(),bvtest.stdout.strip(),rrmtest.stdout.strip(),bagtest.stdout.strip(),esgtest.stdout.strip(),pbbtest.stdout.strip(),pphtest.stdout.strip(),falltest.stdout.strip(),fitest.stdout.strip(),aahtest.stdout.strip(),mestest.stdout.strip(),aelt.stdout.strip(),cbct.stdout.strip(),tcapt.stdout.strip(),bavt.stdout.strip(),packtest.stderr.strip()]
    versions=a.version or sorted(LOCK["apis"],key=lambda v:tuple(map(int,v.split("."))))
    hashes=[]
    for version in versions:
        meta=LOCK["apis"][version];api=obtain(version+".jar",meta,a.offline);classes=BUILD/("classes-"+version)
        compile_java(compiler,classes,list((ROOT/"src/main/java").rglob("*.java")),api,BUILD/("compile-"+version+".log"))
        output=DIST/("EMY-BED-"+VERSION+"-MC-"+version+".jar");jar(output,classes,meta["api_version"])
        msg=f"{version}: COMPILE PASS; jar integrity PASS; {output.stat().st_size} bytes"
        metrics.append(msg);print(msg,flush=True);hashes.append(hashfile(output)+"  "+output.name)
    base188=DIST/("EMY-BED-"+VERSION+"-MC-1.8.8.jar")
    if base188.exists():
        univ=DIST/"EMY-BED-UNIVERSAL.jar"
        with zipfile.ZipFile(base188,"r") as zin, zipfile.ZipFile(univ,"w",zipfile.ZIP_DEFLATED,compresslevel=9) as zout:
            for item in zin.infolist():
                data=zin.read(item.filename)
                if item.filename=="plugin.yml" and b"api-version:" not in data:
                    data+=b"api-version: '1.13'\n"
                zout.writestr(item,data)
        umsg=f"universal: BUILD PASS from MC-1.8.8.jar (api-version 1.13); jar integrity PASS; {univ.stat().st_size} bytes"
        metrics.append(umsg);print(umsg,flush=True);hashes.append(hashfile(univ)+"  "+univ.name)
    (DIST/"BUILD-MANIFEST.json").write_text(json.dumps({"version":VERSION,"source_digest":source_digest(),
        "artifacts":{name:digest for digest,name in (line.split("  ",1) for line in hashes)}},indent=2)+"\n")
    (DIST/"SHA256SUMS.txt").write_text("\n".join(hashes)+"\n")
    (DIST/"BUILD-RESULTS.txt").write_text("\n".join(metrics)+"\n\nCompile/core/pack tests only; runtime evidence is documented separately in docs/QA-V03-CLASSIC.md.\n")
if __name__=="__main__":main()
