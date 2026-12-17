from pathlib import Path
import argparse
import os
import subprocess
import zipfile
import tempfile
import json
import re

parser = argparse.ArgumentParser(description="Verify skin data, packets and exact BlockOffensive integration targets")
parser.add_argument("--libraries", type=Path, required=True)
args = parser.parse_args()
root = Path(__file__).resolve().parent
pack = root.parent
for folder, name in [("dust2 (redetailed)", "dust2"), ("mirage", "mirage"), ("nuke", "nuke")]:
    path = pack / "fpsmatch" / folder / "CSGameMaps" / (name + ".json")
    raw = path.read_bytes()
    assert raw.isascii(), f"{path} must use ASCII Unicode escapes for cross-platform sync"
    assert json.loads(raw)["shops"], f"Missing shop data in {path}"
print("PASS: all three FPSMatch map JSON files are portable ASCII")

subprocess.run(["python3", str(root / "build.py"), "--libraries", str(args.libraries)], check=True)
patched = args.libraries / "net/minecraftforge/forge/1.20.1-47.4.0/forge-1.20.1-47.4.0-client.jar"
jars = [patched] + sorted(args.libraries.rglob("*.jar")) + sorted((pack / "mods").glob("*.jar"))
classpath = os.pathsep.join([str(root / "build/classes"), *map(str, jars)])
tests = root / "build/test-classes"
tests.mkdir(parents=True, exist_ok=True)
runtime = root / "build/test-runtime"
runtime.mkdir(parents=True, exist_ok=True)
subprocess.run(["javac", "--release", "17", "-encoding", "UTF-8", "-proc:none", "-cp", classpath,
                "-d", str(tests), *map(str, sorted((root / "tests").glob("*.java")))], check=True)
weapon_inputs = root / "build/weapon-damage-inputs.json"
subprocess.run(["java", "-ea", "-cp", classpath + os.pathsep + str(tests), "VehicleHealthTest",
                str(next((pack / "mods").glob("superbwarfare-*.jar")))], cwd=runtime, check=True)
subprocess.run(["java", "-ea", "-cp", classpath + os.pathsep + str(tests), "MatchFeedbackTest"], cwd=runtime, check=True)
subprocess.run(["java", "-ea", "-cp", classpath + os.pathsep + str(tests), "WeaponDamageTest",
                str(weapon_inputs) if weapon_inputs.exists() else "--no-workbook",
                str(next((pack / "mods").glob("mcs2_gunpack-*.jar")))], cwd=runtime, check=True)
history_root = tempfile.mkdtemp(prefix="match-history-", dir=runtime)
subprocess.run(["java", "-ea", "-cp", classpath + os.pathsep + str(tests), "dev.minestrike.skins.HistoryStorageTest",
                history_root], cwd=runtime, check=True)
for name, extra in [("CombatSettingsTest", []), ("CombatEditorLayoutTest", [str(root / "build/combat-editor-preview.png")]), ("SkinDataTest", [str(root / "src/main/resources/default-skins.json")]), ("SkinNetworkTest", []), ("ShopAmmoTest", []), ("ReloadViewTest", []), ("AimReturnStateTest", []), ("MatchMovementTest", []), ("PreviewGeometryTest", []), ("dev.minestrike.skins.MusicControlsTest", []), ("MatchVotesTest", []), ("PageVisibilityTest", []), ("BaselineDataTest", []), ("ShopRowsTest", []), ("ShopLifecycleTest", []), ("InventoryPlanTest", []), ("RoundItemsTest", []), ("ShopDeploymentsTest", []), ("RadarPolicyTest", []), ("AudioPolicyTest", []), ("TrailGeometryTest", [])]:
    subprocess.run(["java", "-ea", "-cp", classpath + os.pathsep + str(tests), name, *extra], cwd=runtime, check=True)

subprocess.run(["java", "-ea", "-cp", classpath + os.pathsep + str(tests), "AimTimingTest",
                str(next((pack / "mods").glob("mcs2_gunpack-*.jar"))), str(pack / "config/tacztweaks.json")], cwd=runtime, check=True)

catalog = json.loads((root / "src/main/resources/default-skins.json").read_text(encoding="utf-8"))
subprocess.run(["java", "-ea", "-cp", classpath + os.pathsep + str(tests), "AgentTest",
                str(root / "src/main/resources/default-skins.json")], cwd=runtime, check=True)
subprocess.run(["java", "--add-opens=java.base/java.lang.invoke=ALL-UNNAMED", "-ea", "-cp", classpath + os.pathsep + str(tests), "MusicBoxesTest",
                str(root / "src/main/resources/default-skins.json"),
                str(next((pack / "mods").glob("blockoffensive-*.jar")))], cwd=runtime, check=True)
subprocess.run(["java", "-ea", "-cp", classpath + os.pathsep + str(tests), "PlayerShapeTest",
                str(root / "build/player-shape-mesh.json")], cwd=runtime, check=True)
ids = {s["id"] for group in catalog["groups"] for s in group["skins"]}
original = set(re.findall(r"(?:mcs2|cs2_wt):[a-z0-9_]+", (pack / "skin.txt").read_text(encoding="utf-8")))
assert ids == original, "Bundled catalog does not match skin.txt"
with zipfile.ZipFile(root / "build/libs/mine-strike-skins-0.1.0.jar") as jar:
    assert jar.testzip() is None
    agents = ["ct1_sas", "ct3_ava", "ct4_ksk", "ct6_ricksaw", "ct8_chemhaz",
              "t1_phoenix", "t3_muhlik", "t4_osiris", "t5_romanov", "t7_numberk"]
    for agent in agents:
        for folder, expected in [("entity", (512, 512)), ("gui", (260, 540))]:
            asset = jar.read(f"assets/minestrike_skins/textures/{folder}/agents/{agent}.png")
            assert asset.startswith(b"\x89PNG\r\n\x1a\n")
            assert (int.from_bytes(asset[16:20], "big"), int.from_bytes(asset[20:24], "big")) == expected
    combat_icon = jar.read("assets/minestrike_skins/textures/item/combat_editor.png")
    assert combat_icon.startswith(b"\x89PNG\r\n\x1a\n")
    assert (int.from_bytes(combat_icon[16:20], "big"), int.from_bytes(combat_icon[20:24], "big")) == (16, 16)
    assert json.loads(jar.read("assets/minestrike_skins/models/item/combat_editor.json"))["textures"]["layer0"] == "minestrike_skins:item/combat_editor"
    assert json.loads(jar.read("assets/minestrike_skins/lang/zh_cn.json"))["item.minestrike_skins.combat_editor"] == "玩家数值编辑器"
    aim_config = json.loads(jar.read("minestrike-skins.mixins.json"))
    assert "tacz.aim.ServerAimTimingMixin" in aim_config["mixins"]
    for hook in ["tacz.aim.ClientAimTimingMixin", "superbwarfare.aim.AimTimingMixin", "tacz.reload.AnimationTracksAccess"]:
        assert hook in aim_config["client"] and hook not in aim_config["mixins"]
    assert "minecraft.player.AgentSkinMixin" in json.loads(jar.read("minestrike-skins.mixins.json"))["client"]
    logo = jar.read("assets/minestrike_skins/textures/gui/mvp-music-box.png")
    assert logo.startswith(b"\x89PNG\r\n\x1a\n") and logo[25] == 6, "MVP logo must have RGBA transparency"
    with zipfile.ZipFile(next((pack / "mods").glob("blockoffensive-*.jar"))) as bo:
        sounds = json.loads(bo.read("assets/blockoffensive/sounds.json"))
        tracks = {k: v for k, v in sounds.items() if v.get("subtitle") == "music.for.mvp"}
        assert len(tracks) == 18
        for key, track in tracks.items():
            assert re.fullmatch(r"[a-z0-9_./-]+", key), key
            assert track["music_name"].strip(), key
            sound, = track["sounds"]
            assert re.fullmatch(r"blockoffensive:[a-z0-9_./-]+", sound), sound
            audio = bo.read("assets/blockoffensive/sounds/" + sound.split(":")[1] + ".ogg")
            assert audio.startswith(b"OggS") and b"vorbis" in audio[:128], key
            cover = jar.read("assets/minestrike_skins/textures/gui/mvp_music/" + key + ".png")
            assert cover.startswith(b"\x89PNG\r\n\x1a\n") and cover[16:24] == (256).to_bytes(4, "big") * 2, key
    print("PASS: 18 registered MVP events, valid sound paths, Vorbis audio and 256x256 covers")
    for hook in ["fpsmatch.music.MvpMusicPlayerMixin", "blockoffensive.music.MvpMusicPanelMixin"]:
        assert hook in json.loads(jar.read("minestrike-skins.mixins.json"))["client"]
    assert json.loads(jar.read("pack.mcmeta"))["pack"]["pack_format"] == 15
    assert json.loads(jar.read("assets/minestrike_skins/font/pixel.json"))["providers"][1]["id"] == "minecraft:include/unifont"
    assert b"MixinConfigs: minestrike-skins.mixins.json" in jar.read("META-INF/MANIFEST.MF")
    for name in jar.namelist():
        if name.endswith(".class"):
            assert int.from_bytes(jar.read(name)[6:8], "big") == 61, "Not Java 17 bytecode"

bytecode = subprocess.run(["javap", "-classpath", classpath, "-c", "-p",
                          "com.phasetranscrystal.blockoffensive.map.CSGameMap"], capture_output=True, text=True, check=True).stdout
kit = "private void lambda$giveAllPlayersKits$73(net.minecraft.server.level.ServerPlayer, com.phasetranscrystal.fpsmatch.core.map.BaseTeam);"
assert kit in bytecode, "BlockOffensive kit method changed"
body = bytecode.split(kit, 1)[1].split("\n  private ", 1)[0]
assert body.count("Method net/minecraft/world/item/ItemStack.m_41777_:") == 1, "Kit copy target changed"
assert "public void startGame();" in bytecode and "public void resetGame();" in bytecode
cleanup = "private void lambda$cleanupMap$66(boolean, com.phasetranscrystal.fpsmatch.core.data.PlayerData, net.minecraft.server.level.ServerPlayer);"
assert cleanup in bytecode, "BlockOffensive round cleanup method changed"
cleanup_body = bytecode.split(cleanup, 1)[1].split("\n  private ", 1)[0]
assert cleanup_body.count("Method givePlayerKits:") == 2, "Death and team-switch kit paths changed"
assert "PlayerData.isLiving:()Z" in cleanup_body, "Dead player branch missing"
interface = subprocess.run(["javap", "-classpath", classpath, "-c", "-p",
                           "com.phasetranscrystal.fpsmatch.core.map.GiveStartKitsMap"], capture_output=True, text=True, check=True).stdout
single_kit = "private void lambda$givePlayerKits$2(net.minecraft.server.level.ServerPlayer, com.phasetranscrystal.fpsmatch.core.map.BaseTeam);"
assert single_kit in interface
single_body = interface.split(single_kit, 1)[1].split("\n  private ", 1)[0]
assert "Inventory.m_6211_:()V" in single_body, "Kit application must clear inventory before recoloring issued items"
print("PASS: skin.txt coverage, resources, Java 17, initial/death/team-switch kit integration targets")
print("PASS: ten packaged agent textures and ten current-proportion UI portraits")

for target in ["private void autoStartLogic();", "public void checkRoundVictory();", "public void checkBlastingVictory();"]:
    assert target in bytecode, "Lobby integration target changed: " + target
team_code = subprocess.run(["javap", "-classpath", classpath, "-c", "-p",
                           "com.phasetranscrystal.fpsmatch.core.map.BaseTeam"], capture_output=True, text=True, check=True).stdout
for target in ["public boolean randomSpawnPoints();", "public int getPlayerLimit();", "public int getRemainingLimit();"]:
    assert target in team_code, "Team integration target changed: " + target
with zipfile.ZipFile(root / "build/libs/mine-strike-skins-0.1.0.jar") as jar:
    assert "fpsmatch.lobby.BaseTeamMixin" in json.loads(jar.read("minestrike-skins.mixins.json"))["mixins"]
    background = jar.read("assets/minestrike_skins/textures/gui/match-background.png")
    assert background.startswith(b"\x89PNG\r\n\x1a\n")
print("PASS: lobby automatic-start, single-side elimination, shared-spawn and team-capacity integration targets; match background")

assert "public void startNewRound();" in bytecode
assert "private void roundVictory(com.phasetranscrystal.fpsmatch.core.map.BaseTeam, com.phasetranscrystal.blockoffensive.map.CSGameMap$WinnerReason);" in bytecode
assert "public void cleanupMap();" in bytecode
base_code = subprocess.run(["javap", "-classpath", classpath, "-c", "-p",
                           "com.phasetranscrystal.fpsmatch.core.map.BaseMap"], capture_output=True, text=True, check=True).stdout
assert "public final void mapTick();" in base_code
with zipfile.ZipFile(root / "build/libs/mine-strike-skins-0.1.0.jar") as jar:
    assert "fpsmatch.match.BaseMapMixin" in json.loads(jar.read("minestrike-skins.mixins.json"))["mixins"]
print("PASS: match-start/round-start reset and suspended map-tick integration targets")


def inspect_class(name):
    return subprocess.run(["javap", "-classpath", classpath, "-c", "-p", name],
                          capture_output=True, text=True, check=True).stdout

editor = inspect_class("com.phasetranscrystal.fpsmatch.common.client.screen.EditorShopContainer")
constructor = editor.split("public com.phasetranscrystal.fpsmatch.common.client.screen.EditorShopContainer(int, net.minecraft.world.entity.player.Inventory, net.minecraft.world.item.ItemStack);", 1)[1].split("private void addPlayerInventory", 1)[0]
assert constructor.count("// Method getAllSlots:()Ljava/util/List;") == 1
assert constructor.count("// class net/minecraftforge/items/SlotItemHandler") == 1
assert constructor.count("iconst_5") == 4, "Editor row/column/index constants changed"
assert "sipush        163" in constructor
assert "bipush        24" in editor.split("public void m_150399_", 1)[1].split("public void m_6877_", 1)[0]
assert "private final net.minecraft.world.item.ItemStack guiItemStack;" in editor
slot_editor = inspect_class("com.phasetranscrystal.fpsmatch.common.client.screen.EditShopSlotMenu")
assert "irem" in slot_editor and "idiv" in slot_editor and "replaceDefaultShopData" in slot_editor
opener = inspect_class("com.phasetranscrystal.fpsmatch.common.packet.shop.OpenEditorC2SPacket")
assert "private static void handleOpenEditor(net.minecraft.server.level.ServerPlayer);" in opener
tool = inspect_class("com.phasetranscrystal.fpsmatch.common.item.ShopEditTool")
tool_use = tool.split(" m_7203_(", 1)[1].split("public static void onLeftClickEmpty", 1)[0]
assert tool_use.count("Method net/minecraftforge/network/NetworkHooks.openScreen:") == 1
tool_mixin = inspect_class("dev.minestrike.skins.mixin.fpsmatch.shop.editor.ShopToolOpenMixin")
assert "Method net/minecraft/world/entity/player/Player.m_21120_:" in tool_mixin
assert "Method dev/minestrike/skins/ShopExpansion.prepareTool:" in tool_mixin
category = inspect_class("com.phasetranscrystal.blockoffensive.map.shop.ItemType")
assert "ItemType[] $VALUES;" in category
assert "private com.phasetranscrystal.blockoffensive.map.shop.ItemType(int, boolean);" in category
bar = inspect_class("com.phasetranscrystal.blockoffensive.client.screen.CSGameShopScreen$TypeBarLayout")
assert bar.split("public void", 1)[0].count("iconst_5") == 1
window = inspect_class("com.phasetranscrystal.blockoffensive.client.screen.CSGameShopScreen$WindowLayout")
assert window.count("// float 550.0f") == 1
screen = inspect_class("com.phasetranscrystal.blockoffensive.client.screen.CSGameShopScreen")
assert "public static float calculateScaleFactor(int, int);" in screen
registration = inspect_class("com.phasetranscrystal.fpsmatch.common.client.screen.VanillaGuiRegister")
assert registration.count("Method net/minecraft/client/gui/screens/MenuScreens.m_96206_:") == 2
with zipfile.ZipFile(root / "build/libs/mine-strike-skins-0.1.0.jar") as jar:
    config = json.loads(jar.read("minestrike-skins.mixins.json"))
    for mixin in ["fpsmatch.shop.ShopDataMixin", "fpsmatch.shop.ShopBundleSlotMixin", "minecraft.items.ShopDeployItemMixin", "fpsmatch.shop.FPSMShopMixin", "fpsmatch.shop.editor.ShopEditorContainerMixin", "fpsmatch.shop.editor.ShopEditorAccess", "fpsmatch.shop.editor.ShopOpenEditorMixin", "fpsmatch.shop.editor.ShopToolOpenMixin", "blockoffensive.shop.ShopCategoryMixin", "fpsmatch.shop.editor.ShopSlotMenuAccess", "fpsmatch.shop.editor.ShopSlotMenuMixin"]:
        assert mixin in config["mixins"]
    for mixin in ["fpsmatch.shop.editor.ShopEditorScreenFactoryMixin", "blockoffensive.shop.ShopPurchaseOpenMixin", "xaero.radar.TeamRadarMixin", "xaero.radar.TeamRadarTrackerMixin", "xaero.radar.TeamRadarTrackerReaderMixin"]:
        assert mixin in config["client"]
print("PASS: exact shop row, edit-index, pre-open sync, screen registration and client-only mixin targets")

services = tests / "META-INF/services"
services.mkdir(parents=True, exist_ok=True)
(services / "org.spongepowered.asm.service.IMixinService").write_text("ShopMixinTest$Service\n")
(services / "org.spongepowered.asm.service.IGlobalPropertyService").write_text("ShopMixinTest$Properties\n")
mixin_runtime = [args.libraries / "org/spongepowered/mixin/0.8.5/mixin-0.8.5.jar"]
mixin_runtime += sorted((args.libraries / "org/ow2/asm").glob("*/9.7.1/*.jar"))
mixin_classpath = os.pathsep.join([str(tests), str(root / "src/main/resources"), *map(str, mixin_runtime), classpath])
subprocess.run(["java", "-ea", "-cp", mixin_classpath, "ShopMixinTest"], cwd=runtime, check=True)
with zipfile.ZipFile(next((pack / "mods").glob("tacz-tweaks-*.jar"))) as embedded:
    extras = root / "build/tools/reload-compat-mixinextras.jar"
    extras.parent.mkdir(parents=True, exist_ok=True)
    extras.write_bytes(embedded.read(next(n for n in embedded.namelist() if "mixinextras" in n and n.endswith(".jar"))))
with zipfile.ZipFile(extras) as nested:
    extras_common = root / "build/tools/reload-compat-mixinextras-common.jar"
    extras_common.write_bytes(nested.read(next(n for n in nested.namelist() if n.endswith(".jar"))))
subprocess.run(["java", "-ea", "-cp", str(extras_common) + os.pathsep + str(extras) + os.pathsep + mixin_classpath,
                "ReloadViewTest", "--compat"], cwd=runtime, check=True)

subprocess.run(["java", "-ea", "-cp", str(extras_common) + os.pathsep + str(extras) + os.pathsep + mixin_classpath,
                "CombatSettingsTest", "--compat"], cwd=runtime, check=True)

for filename, package, refmap, selected in [
    ("shape-playeranimator-compat.json", "dev.kosmx.playerAnim.mixin", "player-animation-lib-minecraft_common-refmap.json",
     ["BipedEntityModelMixin", "PlayerModelMixin", "ModelPartMixin", "ArmorFeatureRendererMixin"]),
    ("shape-tacz-compat.json", "com.tacz.guns.mixin", "tacz.refmap.json",
     ["client.HumanoidModelMixin", "client.PlayerModelMixin"]),
]:
    (tests / filename).write_text(json.dumps({"required": True, "minVersion": "0.8", "package": package,
        "compatibilityLevel": "JAVA_17", "refmap": refmap, "client": selected, "injectors": {"defaultRequire": 1}}))
subprocess.run(["java", "-ea", "-cp", mixin_classpath, "PlayerShapeTest", "--compat"], cwd=runtime, check=True)
subprocess.run(["python3", str(root / "tests/audio_openal.py"), "--libraries", str(args.libraries)], check=True)
