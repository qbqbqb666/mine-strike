from pathlib import Path
import argparse, os, shutil, subprocess, zipfile

p = argparse.ArgumentParser()
p.add_argument('--libraries', type=Path, required=True)
p.add_argument('--skins-jar', type=Path, help="Test a newly built skins JAR before installing it")
a = p.parse_args()
root = Path(__file__).resolve().parent
pack = root.parent
runtime = a.libraries / 'net/minecraftforge/forge/1.20.1-47.4.0/forge-1.20.1-47.4.0-client.jar'
assert runtime.is_file(), runtime
cp = os.pathsep.join(map(str, [runtime, *([a.skins_jar.resolve()] if a.skins_jar else []), *sorted(a.libraries.rglob('*.jar')), *sorted((pack/'mods').glob('*.jar'))]))
classes = root/'build/classes'
if classes.exists(): shutil.rmtree(classes)
classes.mkdir(parents=True)
subprocess.run(['javac', '--release', '17', '-encoding', 'UTF-8', '-proc:none', '-cp', cp,
                '-d', str(classes), *map(str, sorted((root/'src/main/java').rglob('*.java')))], check=True)
shutil.copyfile(root/'maps/dust2/Dust2-区域与功能点.json', classes/'minestrike-bots-dust2.json')
output = root/'build/libs/mine-strike-bots-0.1.0.jar'
output.parent.mkdir(parents=True, exist_ok=True)
with zipfile.ZipFile(output, 'w', zipfile.ZIP_DEFLATED) as z:
    z.writestr('META-INF/MANIFEST.MF', 'Manifest-Version: 1.0\r\nMixinConfigs: minestrike-bots.mixins.json\r\n\r\n')
    for base in (classes, root/'src/main/resources'):
        for f in sorted(base.rglob('*')):
            if f.is_file(): z.write(f, f.relative_to(base).as_posix())
(root/'build/classpath.txt').write_text(os.pathsep.join([str(classes), cp]))
print(output)
