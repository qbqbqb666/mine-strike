from pathlib import Path
import argparse, json, os, subprocess, zipfile

parser=argparse.ArgumentParser()
parser.add_argument('--libraries',type=Path,required=True)
parser.add_argument('--skins-jar',type=Path)
args=parser.parse_args()
root=Path(__file__).resolve().parent
subprocess.run(['python3',str(root/'build.py'),'--libraries',str(args.libraries),
                *(['--skins-jar',str(args.skins_jar)] if args.skins_jar else [])],check=True)
cp=(root/'build/classpath.txt').read_text()
tests=root/'build/tests'
tests.mkdir(parents=True,exist_ok=True)
subprocess.run(['javac','--release','17','-encoding','UTF-8','-proc:none','-cp',cp,'-d',str(tests),
                *map(str,sorted((root/'tests').glob('*.java')))],check=True)
runtime=root/'build/test-runtime'
runtime.mkdir(parents=True,exist_ok=True)
services=tests/'META-INF/services'
services.mkdir(parents=True,exist_ok=True)
(services/'org.spongepowered.asm.service.IMixinService').write_text('BotMixinTest$Service\n')
(services/'org.spongepowered.asm.service.IGlobalPropertyService').write_text('BotMixinTest$Properties\n')
engines=[args.libraries/'org/spongepowered/mixin/0.8.5/mixin-0.8.5.jar',
         *sorted((args.libraries/'org/ow2/asm').glob('*/9.7.1/*.jar'))]
run_cp=os.pathsep.join([str(tests),str(root/'src/main/resources'),str(root.parent/'skin-mod/src/main/resources'),*map(str,engines),cp])
subprocess.run(['java','-ea','-cp',run_cp,'BotCoreTest'],cwd=runtime,check=True)
subprocess.run(['java','-ea','-cp',run_cp,'dev.minestrike.bots.PracticeFlowTest'],cwd=runtime,check=True)
subprocess.run(['java','-ea','-cp',run_cp,'dev.minestrike.bots.PersonalOrdersTest'],cwd=runtime,check=True)
subprocess.run(['java','-ea','-cp',run_cp,'dev.minestrike.bots.DustTest'],cwd=runtime,check=True)
for mode in [[],['--server']]:
    subprocess.run(['java','-ea','-cp',run_cp,'BotMixinTest',*mode],cwd=runtime,check=True)
jar=root/'build/libs/mine-strike-bots-0.1.0.jar'
with zipfile.ZipFile(jar) as z:
    assert z.testzip() is None
    config=json.loads(z.read('minestrike-bots.mixins.json'))
    assert all('Render' not in s and 'Menu' not in s and 'GeoArmor' not in s for s in config['mixins'])
    for name in z.namelist():
        if name.endswith('.class'):
            b=z.read(name)
            assert int.from_bytes(b[6:8],'big')==61,name
            assert b'com/csmod/' not in b and b'com/csbots/' not in b,name
print('PASS: JAR CRC, Java17, client/server split and no original csbots/csmod runtime dependencies')
