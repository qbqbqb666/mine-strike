"""Run the bot action checks on a temporary APFS clone of the PCL instance."""
import hashlib
import json
import re
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile

tests = Path(__file__).resolve().parent
bot = tests.parents[1]
pack = bot.parent
libraries = pack.parents[1] / "libraries"

def jvm_arguments():
    logs = Path.home() / "Library/Application Support/PCL.Mac.Refactor/Logs"
    for log in sorted(logs.glob("Log*.log"), key=lambda f: f.stat().st_mtime, reverse=True):
        for line in reversed(log.read_text(errors="replace").splitlines()):
            if str(pack) not in line or "-DlibraryDirectory" not in line or '["-X' not in line:
                continue
            args = json.loads(line[line.index('["-X'):])
            main = "cpw.mods.bootstraplauncher.BootstrapLauncher"
            if main in args:
                return args[:args.index(main)+1]
    raise RuntimeError("未找到本 PCL 实例的 Forge 启动记录")

def check():
    installed=sys.argv[1:2]==["--installed"]
    candidate=sys.argv[1:2]==["--candidate"]
    if not installed and not candidate:
        subprocess.run([sys.executable, str(bot/"build.py"), "--libraries", str(libraries)], check=True)
    with tempfile.TemporaryDirectory(dir=bot/"build", prefix="action-check-") as temporary:
        root = Path(temporary)
        game = root/"game"
        (game/"saves").mkdir(parents=True)
        for name in ("mods","tacz","config","defaultconfigs","fpsmatch","mine-strike-data","resourcepacks",
                     "shaderpacks","customnpcs","easy_npc","options.txt","saves/dust2"):
            subprocess.run(["cp","-cR",str(pack/name),str(game/name)],check=True)
        options = game/"options.txt"
        settings = options.read_text()
        for key, value in {"renderDistance":"10","simulationDistance":"10","pauseOnLostFocus":"false",
                           "enableVsync":"false","maxFps":"30","fullscreen":"false","tutorialStep":"none"}.items():
            settings = re.sub(r"^"+key+r":.*$",key+":"+value,settings,flags=re.M)
        options.write_text(settings)
        mod = "mine-strike-bots-0.1.0.jar"
        if not installed:shutil.copyfile(bot/"build/libs"/mod, game/"mods"/mod)
        skin="mine-strike-skins-0.1.0.jar"
        if candidate:shutil.copyfile(pack/"skin-mod/build/libs"/skin,game/"mods"/skin)
        print("Tested skins JAR SHA-256",hashlib.sha256((game/"mods"/skin).read_bytes()).hexdigest(),flush=True)
        print("Tested bot JAR SHA-256",hashlib.sha256((game/"mods"/mod).read_bytes()).hexdigest(),flush=True)
        classes = root/"classes"
        (classes/"META-INF").mkdir(parents=True)
        (classes/"META-INF/mods.toml").write_text('modLoader="javafml"\nloaderVersion="[47,)"\nlicense="All Rights Reserved"\n[[mods]]\nmodId="actionroomcheck"\nversion="1"\ndisplayName="Test room action check"\n')
        (classes/"bench.mixins.json").write_text(json.dumps({"required":True,"minVersion":"0.8","package":"bench.mixin",
            "compatibilityLevel":"JAVA_17","client":["BenchmarkPause"],"injectors":{"defaultRequire":1}}))
        shutil.copyfile(bot/"src/main/resources/pack.mcmeta",classes/"pack.mcmeta")
        manifest=root/"manifest"
        manifest.write_text("Manifest-Version: 1.0\nMixinConfigs: bench.mixins.json\n\n")
        subprocess.run(["javac","--release","17","-proc:none","-cp",(bot/"build/classpath.txt").read_text(),
            "-d",str(classes),*map(str,tests.glob("*.java"))],check=True)
        subprocess.run(["jar","cfm",str(game/"mods/action-room-check.jar"),str(manifest),"-C",str(classes),"."],check=True)
        native=root/"native-cache"
        native.mkdir()
        args=jvm_arguments()
        for index, arg in enumerate(args):
            if arg.startswith("-Xmx"):
                args[index]="-Xmx4608m"
            elif arg.partition("=")[0] in ("-Djna.tmpdir","-Dorg.lwjgl.system.SharedLibraryExtractPath","-Dio.netty.native.workdir"):
                args[index]=arg.partition("=")[0]+"="+str(native)
        args.extend(["--username","Benchmark","--version",pack.name,"--gameDir",str(game),"--assetsDir",
            str(libraries.parent/"assets"),"--assetIndex","5","--uuid","5d95ff1d062c409b93c42f2342c6b9d3",
            "--accessToken","0","--userType","legacy","--versionType","release","--launchTarget","forgeclient",
            "--fml.forgeVersion","47.4.0","--fml.mcVersion","1.20.1","--fml.forgeGroup","net.minecraftforge",
            "--fml.mcpVersion","20230612.114412","--width","720","--height","480","--quickPlaySingleplayer","dust2"])
        with (bot/"build/live-launch.log").open("w") as log:
            client=subprocess.Popen(["java",*args],cwd=game,stdout=log,stderr=subprocess.STDOUT)
            try:
                suites=sys.argv[2 if installed or candidate else 1:] or ["check_actions","check_decisions","check_interruptions","check_objectives","check_teams"]
                for suite in suites:
                    if suite not in ("check_formal","check_effects","check_match_fixes","check_actions","check_decisions","check_interruptions","check_objectives","check_teams","check_routes","check_dust","check_links","check_round","check_demo","check_demo_long","check_watch","check_awareness","check_coordination","check_economy","check_combat","check_climbs","check_paths","check_tactics","check_endgame","check_cover","check_utility","check_modules","check_personal","check_rally"):raise ValueError(suite)
                    subprocess.run([sys.executable,"-u",str(tests/(suite+".py")),str(game)],check=True)
            finally:
                client.terminate()
                try:client.wait(timeout=45)
                except subprocess.TimeoutExpired:
                    client.kill()
                    client.wait()

if __name__=="__main__":
    check()
