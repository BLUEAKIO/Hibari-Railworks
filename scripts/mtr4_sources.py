"""Generate the MTR 4 projection of the shared 1.20.1 sources."""
from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parents[1]
SKIP = {'RenderPSDAPGDoorMixin', 'RenderRouteBaseMixin', 'ForgeYmtrFontPack'}


def blocks(name, s):
    # MTR 4 exposes game properties through holder.data, with its own half enum.
    s = s.replace('net.minecraft.world.level.block.state.properties.DoubleBlockHalf',
                  'org.mtr.mod.block.IBlock.DoubleBlockHalf')
    s = re.sub(r'\bBlockPSDAPGDoorBase\.TileEntityPSDAPGDoorBase\b', 'dev.hibari.mtr4.DoorEntity', s)
    s = s.replace('BlockPSDTop.TileEntityRouteBase', 'dev.hibari.mtr4.SignEntity')
    s = s.replace('BlockPSDAPGDoorBase.MAX_OPEN_VALUE', 'dev.hibari.mtr4.DoorEntity.FULL')
    s = s.replace('BlockPSDTop.getActualState(level, topPos)',
                  'BlockPSDTop.getActualState(new org.mtr.mapping.holder.WorldAccess(level), new org.mtr.mapping.holder.BlockPos(topPos)).data')
    s = s.replace('IBlock.getVoxelShapeByDirection(', 'dev.hibari.mtr4.Shapes.directional(')
    s = re.sub(r'IBlock\.getStatePropertySafe\((\w+), ([\w.]+)\)', r'\1.getValue(\2)', s)
    s = re.sub(r'\b((?:IBlock|Block(?:PSDAPG(?:Base|DoorBase|GlassEndBase)|PSDTop|APGGlass|Platform))\.(?:FACING|HALF|SIDE(?:_EXTENDED)?|UNLOCKED|TOUCHING_LEFT|TOUCHING_RIGHT|AIR_LEFT|AIR_RIGHT|ARROW_DIRECTION|PERSISTENT))\b', r'\1.data', s)
    if name.endswith('Block'):
        s = re.sub(r'\b((?:getValue|setValue|hasProperty)\((?:FACING|HALF|SIDE|AIR_LEFT|AIR_RIGHT|TOUCHING_LEFT|TOUCHING_RIGHT))\b',r'\1.data',s)
        s = re.sub(r'@Override\s+public (?:@NotNull )?Item asItem\(\) \{\s+return (.*?);\s+}',
                   r'@Override\n\tpublic org.mtr.mapping.holder.Item asItem2() {\n\t\treturn new org.mtr.mapping.holder.Item(\1);\n\t}',s)
        s = s.replace('createBlockEntity(BlockPos pos, BlockState state) {',
                      'createBlockEntity(org.mtr.mapping.holder.BlockPos p, org.mtr.mapping.holder.BlockState s) {\n\t\tBlockPos pos = p.data; BlockState state = s.data;')
        # BlockWithEntity ticks the entity rather than the block.
        s = re.sub(r'\s+@Override\s+public BlockEntityType<\? extends BlockEntityExtension> getType\(\) \{.*?\n\t}', '', s, flags=re.S)
        s = re.sub(r'\s+@Override\s+public <T extends BlockEntityExtension> void tick\(.*?\n\t}', '', s, flags=re.S)
        h = 'org.mtr.mapping.holder.'
        if 'getShape(' in s:
            s = re.sub(r'@Override\s+public (?:@NotNull )?VoxelShape getShape\([^)]*\) \{',
                       f'@Override\n\tpublic {h}VoxelShape getOutlineShape2({h}BlockState s, {h}BlockView w, {h}BlockPos p, {h}ShapeContext ctx) {{\n\t\treturn new {h}VoxelShape(hibariShape(s.data));\n\t}}\n\n\tprivate static VoxelShape hibariShape(BlockState state) {{',s)
        s = re.sub(r'@Override\s+public (?:@NotNull )?ItemStack getCloneItemStack\([^)]*\) \{',
                   f'@Override\n\tpublic {h}ItemStack getPickStack2({h}BlockView w, {h}BlockPos p, {h}BlockState s) {{\n\t\treturn new {h}ItemStack(pick(w.data, p.data));\n\t}}\n\n\tprivate ItemStack pick(BlockGetter level, BlockPos pos) {{',s)
        s = re.sub(r'@Override\s+public (?:@NotNull )?InteractionResult use\([^)]*\) \{',
                   f'@Override\n\tpublic {h}ActionResult onUse2({h}BlockState s, {h}World w, {h}BlockPos p, {h}PlayerEntity player, {h}Hand hand, {h}BlockHitResult hit) {{\n\t\tLevel level = w.data; BlockPos pos = p.data; BlockState state = s.data;',s)
        s = s.replace('return InteractionResult.sidedSuccess(level.isClientSide);', f'return {h}ActionResult.success(level.isClientSide);')
        for before, after, arg in [('onPlace', 'onBlockAdded2', 'previous'), ('onRemove','onStateReplaced2','next')]:
            s = s.replace(f'{before}(BlockState state, Level level, BlockPos pos, BlockState {arg}, boolean moving) {{',
                          f'{after}({h}BlockState s, {h}World w, {h}BlockPos p, {h}BlockState other, boolean moving) {{\n\t\tBlockState state = s.data, {arg} = other.data; Level level = w.data; BlockPos pos = p.data;')
            s = s.replace(f'super.{before}(state, level, pos, {arg}, moving)', f'super.{after}(s, w, p, other, moving)')
    if name == 'PsdItem':
        s = s.replace('door ? state.setValue(BlockPSDAPGDoorBase.SIDE.data,',
                      'door ? state.setValue(BlockPSDAPGDoorBase.UNLOCKED.data, true).setValue(BlockPSDAPGDoorBase.SIDE.data,')
    if name.endswith('DoorBlockEntity'):
        s = s.replace('return doorOpenValue;', 'return level != null && level.isClientSide ? Math.round((float) getDoorValue() * FULL) : doorOpenValue;')
    return s


SIGNS = {'PsdGlassColorStripTopRenderer', 'PsdGlassEndTopRenderer', 'LanzhouPsdEndTopRenderer', 'MainApgGlassRenderer'}


def native_sign(s):
    for typ in ['BlockPos','BlockState','Direction']:
        s = re.sub(r'import net.minecraft.[\w.]+\.'+typ+';', f'import org.mtr.mapping.holder.{typ};',s)
    s = s.replace('import net.minecraft.world.level.BlockGetter;', 'import org.mtr.mapping.holder.World;')
    s = s.replace('BlockGetter world','World world').replace('BlockEntityRenderDispatcher dispatcher','Argument dispatcher')
    s = s.replace('net.minecraft.world.level.block.state.properties.DoubleBlockHalf','org.mtr.mod.block.IBlock.DoubleBlockHalf')
    s = s.replace('import mtr.', 'import org.mtr.mod.')
    s = s.replace('import org.mtr.mod.client.ClientData;', 'import org.mtr.mod.client.DynamicTextureCache;')
    s = s.replace('import org.mtr.mod.render.RenderTrains;', 'import org.mtr.mod.render.MainRenderer;\nimport org.mtr.mod.render.QueuedRenderLayer;')
    s = s.replace('BlockPSDTop.ARROW_DIRECTION);','3, BlockPSDTop.ARROW_DIRECTION);').replace('BlockAPGGlass.ARROW_DIRECTION);','2, BlockAPGGlass.ARROW_DIRECTION);')
    s = s.replace('RenderTrains.QueuedRenderLayer.', 'QueuedRenderLayer.').replace('RenderTrains.scheduleRender','MainRenderer.scheduleRender')
    s = s.replace('ClientData.DATA_CACHE.', 'DynamicTextureCache.instance.').replace('.resourceLocation', '.identifier')
    s = s.replace('(matrices, vertices) ->','(matrices, offset) ->').replace('transform(matrices);','transform(matrices, offset);')
    s = s.replace('drawTexture(matrices, vertices,','drawTexture(matrices,').replace('matrices.popPose()', 'matrices.pop()')
    return s


def client(name, s):
    if 'new GuidedPsdDoorRenderer' in s:
        # MTR 4 supplies its own renderer for the stock PSD top.
        s = re.sub(r'\s*BlockEntityRenderers.register\(mtr.BlockEntityTypes.PSD_TOP_TILE_ENTITY.get\(\),.*?;','',s, flags=re.S)
        s = s.replace('import mtr.render.RenderPSDTop;', '').replace('import mtr.render.RenderPSDAPGDoor;', '')
        for renderer in SIGNS | {'GuidedPsdDoorRenderer<>'}:
            s = s.replace(renderer+'(context.getBlockEntityRenderDispatcher()',renderer+'(new org.mtr.mapping.mapper.BlockEntityRenderer.Argument(context)')
    if name == 'GuidedPsdDoorRenderer':
        s = s.replace('import mtr.render.RenderPSDAPGDoor;', 'import org.mtr.mod.render.RenderPSDAPGDoor;\nimport net.minecraft.client.renderer.blockentity.BlockEntityRenderer;')
        s = s.replace('extends RenderPSDAPGDoor<T> {','implements BlockEntityRenderer<T> {\n\tprivate final RenderPSDAPGDoor<T> delegate;')
        s = s.replace('BlockEntityRenderDispatcher dispatcher', 'org.mtr.mapping.mapper.BlockEntityRenderer.Argument dispatcher')
        s = s.replace('super(dispatcher, type);','delegate = new RenderPSDAPGDoor<>(dispatcher, type);').replace('super.render(', 'delegate.render(')
    if name == 'HibariRailworksForge':
        s = s.replace('bus.addListener(ForgeYmtrFontPack::addPack);', '')
    if name == 'EditRouteScreenMixin':
        # The vanilla input wrapper is final in MTR 4. Override its extension point instead.
        s = s.replace('extends Screen {', 'extends org.mtr.mod.screen.MTRScreenBase {')
        s = s.replace('super(title);', 'super((org.mtr.mapping.mapper.ScreenExtension) null);')
        s = s.replace('mouseScrolled(', 'mouseScrolled2(')
        # Leave clearance for MTR 4's longer announcements checkbox.
        s = s.replace('int supplyX = Math.max(190, width / 2);',
                      'int supplyX = Math.min(width - 106, Math.max(232, width / 2));')
    if name.startswith('Edit'):
        s = s.replace('mtr.data.NameColorDataBase','org.mtr.core.data.NameColorDataBase')
        s = s.replace('method = "init",','method = "init2", remap = false,').replace('method = "render",','method = "render", remap = false,')
        s = s.replace('Lmtr/screen/', 'Lorg/mtr/mod/screen/').replace('String editingExit,','org.mtr.core.data.StationExit editingExit,')
        s = s.replace('GuiGraphics graphics,', 'org.mtr.mapping.mapper.GraphicsHolder graphics,')
        s = s.replace('graphics.drawString(font, ', 'dev.hibari.mtr4.Labels.draw(graphics, ')
        for typ in ['Station','Route']:
            target = f'({typ}) ((EditNameColorScreenBaseAccessor) this).kivotosrailway$getData()'
            s = s.replace(target, f'ClientData.edit((org.mtr.core.data.{typ}) ((EditNameColorScreenBaseAccessor) this).kivotosrailway$getData())')
        if name == 'EditRouteScreenMixin':
            s = s.replace('final Map<Long, Station> stations =',
                          'final var dashboard = ClientData.dashboard();\n\t\t\tfinal Map<Long, Station> stations =')
            s = s.replace('ClientData.DATA_CACHE.', 'dashboard.')
    if name == 'StationNumberScreen':
        s = s.replace('ClientData.DATA_CACHE.', 'dashboard.').replace('ClientData.ROUTES.stream()',
                      'final var dashboard = ClientData.dashboard();\n\t\tdashboard.routes.stream()')
    s = s.replace('import mtr.MTRClient;', '').replace('entity.getOpen(MTRClient.getLastFrameDuration())', 'entity.getOpen()').replace('entity.getOpen(0)', 'entity.getOpen()')
    s = s.replace('import mtr.render.MoreRenderLayers;', '').replace('MoreRenderLayers.getExterior(', 'net.minecraft.client.renderer.RenderType.entityCutout(')
    s = s.replace('import mtr.render.RenderTrains;', '').replace(' || RenderTrains.shouldNotRender(pos, RenderTrains.maxTrainRenderDistance, null)', '')
    s = s.replace('import mtr.mappings.BlockEntityRendererMapper;', 'import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;')
    s = s.replace('extends BlockEntityRendererMapper<','implements BlockEntityRenderer<').replace('super(dispatcher);','')
    return s


def server(name, s):
    # Keep the original validation, rate limits and success/denial callbacks. Only
    # dispatch the three existing edit handlers after the simulator has replied.
    if name == 'StationCodeService':
        s = s.replace('dirtyLevels.clear();\n\t}\n\n\tpublic void updateBatch',
                      'dirtyLevels.clear();\n\t\tRailwayData.clear();\n\t}\n\n\tpublic void updateBatch')
        s = s.replace('for (final var dimension : dirtyLevels)',
                      'RailwayData.flush(server);\n\t\tfor (final var dimension : dirtyLevels)')
    if name in ('StationCodeNetworking', 'ForgeDisplayNetwork'):
        pattern = r'(server\.execute|context\.enqueueWork)\(\(\) -> (CODES\.update(?:Batch)?\([^\n]+\)|\{\s+if \(POWER_SUPPLIES\.update\(.*?\n\s+\})\);'
        s, count = re.subn(pattern, r'\1(() -> dev.hibari.mtr4.RailwayData.edit(player, () -> \2));', s, flags=re.S)
        if count != 3:
            raise ValueError(f'{name}: expected code, batch and power handlers, found {count}')
    return s


def convert(name, s):
    if name in ('PsdRouteIndexRegression', 'GuangzhouWaistRegression'):
        s = s.replace('import mtr.data.TransportMode;', '')
        s = re.sub(r'new Station\((\d+)\)', r'new Station(\1, "")', s)
        s = re.sub(r'new Route\((\w+), TransportMode.TRAIN\)', r'new Route(\1)', s)
        s = re.sub(r'new Route.RoutePlatform\((\w+)\)', r'new Route.RoutePlatform(\1, "")', s)
    if name in SIGNS:
        return native_sign(s)
    s = server(name, client(name, s))
    s = s.replace('mtr.block.', 'org.mtr.mod.block.')
    s = s.replace('mtr.mappings.BlockEntityMapper', 'org.mtr.mapping.mapper.BlockEntityExtension')
    s = s.replace('BlockEntityMapper', 'BlockEntityExtension')
    s = s.replace('mtr.data.', 'dev.hibari.mtr4.').replace('mtr.client.', 'dev.hibari.mtr4.')
    s = s.replace('mtr.render.', 'dev.hibari.mtr4.').replace('mtr.mappings.', 'dev.hibari.mtr4.')
    s = s.replace('mtr.MTRClient', 'dev.hibari.mtr4.MTRClient')
    s = s.replace('Route.CircularState.', 'org.mtr.core.data.Route.CircularState.')
    s = s.replace('ClientData.DATA_CACHE', 'ClientData.current()').replace('ClientData.PLATFORMS', 'ClientData.current().platformIdMap.values()')
    s = s.replace('ClientData.ROUTES', 'ClientData.current().routes')
    s = s.replace('mtr.screen.', 'org.mtr.mod.screen.')
    return blocks(name, s) if 'org.mtr.mod.block.' in s else s


def generate(loader, output):
    assert loader in ('fabric', 'forge')
    expected = ROOT / loader / 'build/1.20.1-mtr4/generated/mtr4'
    if expected.resolve() != output.resolve():
        raise ValueError(output)
    targets = set()
    for project in ('common', loader):
        for part in ('main', 'client', 'test'):
            base = ROOT / project / 'src' / part / 'java'
            dest = 'main' if part == 'client' and loader == 'forge' else part
            for path in base.rglob('*.java'):
                if path.stem in SKIP or (part == 'test' and path.stem.endswith('RuntimeChecks')):
                    continue
                target = output / dest / path.relative_to(base)
                targets.add(target)
                content = convert(path.stem, path.read_text(encoding='utf-8'))
                if not target.exists() or target.read_text(encoding='utf-8') != content:
                    target.parent.mkdir(parents=True, exist_ok=True)
                    target.write_text(content, encoding='utf-8')
    for path in output.rglob('*.java'):
        if path not in targets:
            path.unlink()


if __name__ == '__main__':
    generate(sys.argv[1], Path(sys.argv[2]))
