from pathlib import Path
import json
import re
import sys
from zipfile import ZipFile

from check_public_names import check_archive, check_sources
from check_ymtr_compat import ClassInfo, check_door_number_rendering, resolve
from fetch_mtr_405 import FILES, verify


ROOT = Path(__file__).resolve().parents[1]


def check_doors(archive, loader):
    names = set(archive.namelist())
    blockstates = ROOT / 'resources/assets/hibarirail/blockstates'
    item_models = ROOT / 'resources/assets/hibarirail/models/item'
    blocks = {p.stem for p in blockstates.glob('*.json')
              if '_psd_' in p.stem or '_apg_' in p.stem or '_emergency' in p.stem}
    items = {p.stem for p in item_models.glob('*.json')
             if '_psd_' in p.stem or '_apg_' in p.stem or '_emergency' in p.stem
             or p.stem in ('door_number_tool', 'utility_key')}
    items = items - {path for path in items if '_top' in path or '_swing' in path}
    assert len(blocks) == 43 and len(items) == 44, (blocks, items)
    assert 'hoshino_apg_glass_end' in blocks & items
    for path in blocks:
        state = archive.read(f'assets/hibarirail/blockstates/{path}.json').decode()
        assert json.loads(state), path
        for namespace, model in re.findall(r'"model"\s*:\s*"([^:"]+):([^"]+)"', state):
            if namespace == 'hibarirail':
                assert f'assets/{namespace}/models/{model}.json' in archive.namelist(), model
    for path in blocks - items:
        assert f'assets/hibarirail/models/item/{path}.json' not in names, path
    for path in items:
        assert json.loads(archive.read(f'assets/hibarirail/models/item/{path}.json')), path
    for language in ('en_us', 'zh_cn', 'zh_hk', 'zh_tw'):
        labels = json.loads(archive.read(f'assets/hibarirail/lang/{language}.json'))
        for path in items:
            assert labels.get(f'item.hibarirail.{path}') or labels.get(f'block.hibarirail.{path}'), (language, path)
    models = []
    for style in ('mtr', 'hoshino', 'tokyu', 'guangzhou', 'lanzhou'):
        folder = f'assets/hibarirail/models/block/railway/{style}-railway-platform-door/'
        for directory in (('emergency', 'apg_emergency') if style == 'mtr' else ('emergency',)):
            models.extend(folder + directory + '/' + leaf for leaf in ('left', 'right', 'wide_left', 'wide_right'))
    for style in ('hoshino', 'tokyu', 'guangzhou', 'lanzhou'):
        folder = f'assets/hibarirail/models/block/railway/{style}-railway-platform-door/'
        if style != 'guangzhou':
            models.append(folder + style + '_psd_top_door_lamp')
        for side in ('left', 'right'):
            if style == 'lanzhou':
                models.extend(folder + f'lanzhou_door_{side}_{half}' for half in ('lower', 'upper'))
            else:
                models.append(folder + f'{style}_psd_door_leaf_{side}_full')
            if style == 'hoshino':
                models.extend((folder + f'hoshino_apg_door_leaf_{side}_full', folder + f'hoshino_apg_plug_{side}',
                               folder + f'hoshino_apg_lamp_lit_{side}'))
    for model in models:
        assert json.loads(archive.read(model + '.json')), model
    waist = 'assets/hibarirail/psd/guangzhou_2017/waist/'
    for part in ('door_leaf_left', 'door_leaf_right', 'glass', 'glass_end_left', 'glass_end_right', 'glass_end_straight'):
        geometry = json.loads(archive.read(waist + part + '.json'))
        for texture in geometry.get('textures', {}).values():
            assert 'assets/' + texture.replace(':', '/') in archive.namelist(), texture
    render = 'dev/hibari/client/render/'
    for renderer in ('TransitDoorRenderer', 'TransitCoverRenderer', 'GuangzhouDoorWaistRenderer', 'DoorLeafMesh',
                     'SwingEmergencyRenderer', 'TransitCoverRenderer$HalfEmergency', 'TransitDoorNumber',
                     'GuangzhouDoorBadge', 'TransitDoorWarnings',
                     'DoorGlassModels' if loader == 'fabric' else 'TransitGlassModel'):
        assert render + renderer + '.class' in archive.namelist(), renderer
    network = 'door/number/DoorNumberNetworking' if loader == 'fabric' else 'forge/network/ForgeDoorNumberNetwork'
    for component in (network, 'item/UtilityKeyItem', 'door/SwingEmergencyDoorBlock', 'door/SwingEmergencyDoorItem',
                      'door/ApgEmergencyDoorBlock$Anchor', 'door/number/DoorNumberToolItem', 'door/number/DoorNumbers',
                      'door/number/DoorNumberService', 'door/number/DoorNumberTarget', 'door/number/DoorNumberSync',
                      'client/network/DoorNumberClient', 'client/network/DoorNumberCache',
                      'door/settings/DoorSettings', 'door/settings/DoorSettingsService', 'door/settings/DoorPair',
                      'door/lamp/TransitTrainAdapter', 'door/lamp/PlatformWarningTracker', 'client/screen/DoorSettingsScreen',
                      'client/screen/DoorNumberPreviewScreen', 'client/screen/DoorOutsideAutoScreen'):
        assert 'dev/hibari/' + component + '.class' in names, component
    service = ClassInfo(archive.read('dev/hibari/door/number/DoorNumberService.class'))
    methods = {name for field, owner, name, descriptor in service.references if not field}
    assert {'canEdit', 'groups', 'matches', 'commit', 'sync', 'preview'} <= methods, methods
    cover = ClassInfo(archive.read('dev/hibari/door/PlatformCover.class'))
    calls = {name for field, owner, name, descriptor in cover.references if not field}
    assert 'checkHoldingBrush' in calls and not {'checkHoldingItem', 'onUse2', 'getShearsMapped'} & calls
    door = ClassInfo(archive.read('dev/hibari/door/HibariRailworksFacilities$DoorEntity.class'))
    assert any(owner.endswith('/PlatformDesign') and method == 'warningByDefault' for _, owner, method, _ in door.references)
    for renderer in ('TransitDoorRenderer', 'TransitCoverRenderer'):
        info = ClassInfo(archive.read(render + renderer + '.class'))
        assert any(owner == render + 'TransitDoorWarnings' and method == 'lit'
                   for _, owner, method, _ in info.references), renderer


def check_station_codes(archive, loader):
    names = set(archive.namelist())
    base = 'dev/hibari/'
    for component in (
            'station/StationCodes', 'station/StationCodeEdit', 'station/StationCodeEdit$Batch',
            'station/BranchEdit', 'station/ExpressEdit', 'station/BranchTopology',
            'station/BranchTopology$Key', 'station/StationCodeService',
            'station/LinePowerSupplyService', 'station/LinePowerSupply',
            'station/TransitServerData', 'door/waist/GuangzhouWaistLayouts',
            'client/StationCodeDisplay', 'client/network/StationCodeSnapshot',
            'client/network/StationCodeClient', 'client/screen/StationCodePreview',
            'client/screen/RouteStationNumberScreen', 'client/screen/StationNumberScreen',
            'client/screen/TransitStationData',
            'client/screen/RouteSettingsScreen',
            'client/render/GuangzhouTileBudget', 'client/render/GuangzhouBranchLayout',
            'client/render/GuangzhouPsdTextureCache', 'client/render/PsdClientResources',
            'client/render/PsdDisplayCache', 'client/render/PsdRouteVisibility',
            'client/render/PsdRouteIndex', 'client/render/TransitPlatformLookup',
            'client/render/TransitWaistSupply', 'client/render/TransitGuangzhouSigns',
            'client/render/HoshinoPsdSignTextureCache', 'client/render/TransitHoshinoSigns',
            'client/render/TokyuPsdTextureCache', 'client/render/TransitTokyuSigns',
            'client/render/LanzhouPsdSignTextureCache', 'client/render/LanzhouPsdRouteTextureCache',
            'client/render/LanzhouGlassRuns', 'client/render/TransitLanzhouSigns',
            'client/render/TransitPsdDraw', 'client/render/TransitColorStripCache',
            'client/render/TransitColorStrip',
            'client/render/PlatformArrowVisibility',
            'client/mixin/TransitEditNameColorScreenBaseAccessor',
            'client/mixin/TransitEditRouteScreenMixin',
            'client/mixin/TransitEditStationScreenMixin', 'client/mixin/TransitClientDataMixin'):
        assert base + component + '.class' in names, component
    network = 'station/StationCodeNetworking' if loader == 'fabric' else 'forge/network/ForgeStationCodeNetwork'
    assert base + network + '.class' in names, network
    service = ClassInfo(archive.read(base + 'station/StationCodeService.class'))
    methods = {name for name, descriptor in service.methods}
    assert {'migrateColor', 'updateBatch', 'update', 'snapshot', 'flush'} <= methods, methods


def check(loader, artifact, game='1.20.1'):
    dependency = ROOT / 'local-deps' / 'mtr' / f'MTR-{loader}-4.0.5+{game}.jar'
    verify(dependency, FILES[game][loader][1])
    with ZipFile(artifact) as archive, ZipFile(dependency) as upstream:
        check_sources()
        check_archive(archive)
        names = set(archive.namelist())
        assert not any(name.startswith(('mtr/', 'org/mtr/')) or name.endswith('.jar') for name in names)
        config = 'hibarirail.mtr4.mixins.json'
        common_config = 'hibarirail.mtr4.common.mixins.json'
        lamps = json.loads(archive.read(config))
        assert lamps['required'] and lamps['client'] == ['VehicleProgressAccessor', 'TransitDoorLightMixin',
                                                          'TransitClientDataMixin',
                                                          'TransitEditNameColorScreenBaseAccessor',
                                                          'TransitEditRouteScreenMixin',
                                                          'TransitEditStationScreenMixin']
        for mixin in lamps['client']:
            assert lamps['package'].replace('.', '/') + '/' + mixin + '.class' in names
        lamp_class = archive.read(lamps['package'].replace('.', '/') + '/TransitDoorLightMixin.class')
        assert b'org/spongepowered/asm/mixin/injection/invoke/arg/Args' not in lamp_class, \
            'door lamp mixin must not use @ModifyArgs; its runtime Args classes fail under Forge userdev'
        assert b'org/spongepowered/asm/synthetic' not in lamp_class
        server_mixins = json.loads(archive.read(common_config))
        assert server_mixins['required'] and server_mixins['mixins'] == ['LegacyDoorIdMixin', 'TransitDoorRedstoneMixin']
        assert not server_mixins.get('client')
        for mixin in server_mixins['mixins']:
            path = server_mixins['package'].replace('.', '/') + '/' + mixin + '.class'
            assert path in names
            assert not any(name.startswith('net/minecraft/client/') for name in ClassInfo(archive.read(path)).classes), path
        vehicle = ClassInfo(upstream.read('org/mtr/core/generated/data/VehicleSchema.class'))
        assert ('railProgress', 'D') in vehicle.fields
        door = ClassInfo(upstream.read('org/mtr/mod/block/BlockPSDAPGDoorBase$BlockEntityBase.class'))
        assert ('receivedRedstonePower', '(Lorg/mtr/mapping/holder/World;Lorg/mtr/mapping/holder/BlockPos;Lorg/mtr/mapping/holder/BlockState;)Z') in door.methods
        renderer = ClassInfo(upstream.read('org/mtr/mod/render/RenderPSDAPGDoor.class'))
        assert ('render', '(Lorg/mtr/mod/block/BlockPSDAPGDoorBase$BlockEntityBase;FLorg/mtr/mapping/mapper/GraphicsHolder;II)V') in renderer.methods
        assert any(owner == 'org/mtr/mod/render/MainRenderer' and name == 'scheduleRender' and
                   descriptor == '(Lorg/mtr/mapping/holder/Identifier;ZLorg/mtr/mod/render/QueuedRenderLayer;Ljava/util/function/BiConsumer;)V'
                   for _, owner, name, descriptor in renderer.references)
        if loader == 'fabric':
            metadata = json.loads(archive.read('fabric.mod.json'))
            assert metadata['depends']['minecraft'] == game
            assert metadata['depends']['mtr'] == '4.0.5'
            for group in ('main', 'client'):
                for entry in metadata['entrypoints'][group]:
                    assert entry.replace('.', '/') + '.class' in names, entry
            creative = 'hibarirail.client.mixins.json'
            assert metadata['mixins'] == [{'config': common_config},
                                           {'config': creative, 'environment': 'client'},
                                           {'config': config, 'environment': 'client'},
                                           {'config': 'hibarirail.mtr4.fabric.mixins.json', 'environment': 'client'}]
            mixins = json.loads(archive.read(creative))
            assert mixins['client'] == []
            assert mixins['refmap'] in names
            fabric_mixins = json.loads(archive.read('hibarirail.mtr4.fabric.mixins.json'))
            client_map = 'hibarirail.client.refmap.json'
            assert fabric_mixins.get('refmap') == client_map, fabric_mixins
            assert json.loads(archive.read('hibarirail.mtr4.mixins.json')).get('refmap') == client_map
            dispatcher = fabric_mixins['package'].replace('.', '/') + '/TransitBlockRenderDispatcherMixin'
            assert 'renderBatched' in json.loads(archive.read(client_map))['mappings'][dispatcher]
            assert fabric_mixins['required'] and fabric_mixins['client'] == [
                'TransitBlockRenderDispatcherMixin', 'TransitChunkRenderInfoAccessor',
                'TransitIndigoPlatformArrowMixin']
            for mixin in fabric_mixins['client']:
                assert fabric_mixins['package'].replace('.', '/') + '/' + mixin + '.class' in names
        else:
            mods_toml = archive.read('META-INF/mods.toml').decode()
            assert 'versionRange="[4.0.5]"' in mods_toml
            upper = '1.20.5' if game == '1.20.4' else '1.20.2'
            assert f'versionRange="[{game},{upper})"' in mods_toml
            manifest = re.sub(r'\r*\n ', '', archive.read('META-INF/MANIFEST.MF').decode())
            assert 'MixinConfigs: ' + common_config + ',' + config in manifest.splitlines()
            assert 'dev/hibari/forge/HibariRailworksForge.class' in names
        check_station_codes(archive, loader)
        check_doors(archive, loader)
        classes = {}
        members = set()
        pending = set()
        for name in names:
            if not name.endswith('.class'):
                continue
            data = archive.read(name)
            info = ClassInfo(data)
            check_door_number_rendering(name, info)
            assert not any(ref.startswith('mtr/') for ref in info.classes), name
            pending.update(ref for ref in info.classes if ref.startswith('org/mtr/'))
            pending.update(match.decode() for match in re.findall(rb'L(org/mtr/[\w$/]+);', data))
            members.update(member for member in info.references if member[1].startswith('org/mtr/'))
        while pending:
            name = pending.pop()
            if name in classes:
                continue
            info = ClassInfo(upstream.read(name + '.class'))
            classes[name] = info
            pending.update(base for base in [info.parent, *info.interfaces] if base.startswith('org/mtr/'))
        for field, owner, name, descriptor in sorted(members):
            if not field and classes[owner].parent == 'java/lang/Enum' and (name, descriptor) == ('ordinal', '()I'):
                continue
            assert resolve(classes, owner, field, name, descriptor), (owner, name, descriptor)
        required = ('block/BlockPSDDoor', 'block/BlockAPGDoor', 'render/RenderPSDAPGDoor', 'render/RenderAPGGlass')
        assert all('org/mtr/mod/' + name in classes for name in required)
        print(f'{loader} MTR 4.0.5: {len(classes)} types, {len(members)} members, 43 blocks, 44 items, numbering, covers and door lamps OK')


if __name__ == '__main__':
    check(sys.argv[1], Path(sys.argv[2]), sys.argv[3] if len(sys.argv) > 3 else '1.20.1')
