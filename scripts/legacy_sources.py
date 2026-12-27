"""Generate version-specific MTR 3 sources under build/."""
from pathlib import Path
import re
import sys


def translate(name, src, loader):
    # Mojang renames and changed constructors between 1.18 and 1.20.
    replacements = {
        'net.minecraft.core.registries.BuiltInRegistries': 'net.minecraft.core.Registry',
        'BuiltInRegistries.': 'Registry.',
        'net.minecraft.util.RandomSource': 'java.util.Random',
        'RandomSource.create()': 'new Random()', 'RandomSource': 'Random',
        'Component.translatable(': 'new net.minecraft.network.chat.TranslatableComponent(',
        'Component.empty()': 'net.minecraft.network.chat.TextComponent.EMPTY',
        'Component.literal(': 'new net.minecraft.network.chat.TextComponent(',
        'player.serverLevel()': 'player.getLevel()', 'player.level()': 'player.level',
        '.canBeReplaced()': '.getMaterial().isReplaceable()',
        'net.minecraft.world.item.CreativeModeTab.Output': 'java.util.function.Consumer<net.minecraft.world.level.ItemLike>',
        'import net.minecraft.world.level.block.state.properties.BlockSetType;': '',
        ', BlockSetType.STONE, 20, false': '', ', BlockSetType.STONE': '',
        ', BlockSetType type, int ticksToStayPressed, boolean arrowsCanPress': '', ', BlockSetType type': '',
        'extends ButtonBlock implements': 'extends net.minecraft.world.level.block.StoneButtonBlock implements',
        'super(properties, type, ticksToStayPressed, arrowsCanPress)': 'super(properties)',
        'super(sensitivity, properties, type)': 'super(sensitivity, properties)',
        'super(properties, woodType)': 'super(properties)',
    }
    if loader == 'fabric':
        replacements.update({
            'BlockEntityType.Builder.of(': 'net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder.create(',
            'BlockEntityRenderers.register(': 'net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry.register(',
            'wrapped.emit': '((net.fabricmc.fabric.api.renderer.v1.model.FabricBakedModel) wrapped).emit',
            '.blendMode(BlendMode.': '.blendMode(0, BlendMode.',
        })
    for before, after in replacements.items():
        src = src.replace(before, after)
    if name == 'EmergencyDoorBlock':
        src = src.replace('user.serverLevel()', 'user.getLevel()')
    if name == 'SwingEmergencyDoorBlock':
        src = src.replace('Properties.of()', 'Properties.of(net.minecraft.world.level.material.Material.METAL)')
        src = src.replace('.pushReaction(PushReaction.BLOCK)', '')
        src = src.replace('private static final int SYNC', '@Override\n\tpublic PushReaction getPistonPushReaction(BlockState state) { return PushReaction.BLOCK; }\n\n\tprivate static final int SYNC')
    if 'GuiGraphics' in src or name == 'EditStationScreenMixin':
        src = src.replace('$lineCode.getX()', '$lineCode.x')
        src = src.replace('net.minecraft.client.gui.GuiGraphics', 'com.mojang.blaze3d.vertex.PoseStack').replace('GuiGraphics', 'PoseStack')
        src = re.sub(r'graphics\.(drawString|drawCenteredString|fill)\(', r'\1(graphics, ', src)
        src = re.sub(r'([fF]ield)\.get([XY])\(\)', lambda m: m[1] + '.' + m[2].lower(), src)
        src = re.sub(r'field.setY\((.+)\);', r'field.y = \1;', src).replace('field.setFocused(', 'field.setFocus(')
        src = re.sub(r'Button\.builder\((.*?)\)\s*\.bounds\((.*?)\)\.build\(\)', r'new Button(\2, \1)', src, flags=re.S)
    if name == 'StationCodePreview':
        src = src.replace('drawString(graphics, font, ', 'font.draw(graphics, ')
        src = src.replace('graphics.renderTooltip(font, font.split(hint, 140), mouseX, mouseY);',
                          'if (net.minecraft.client.Minecraft.getInstance().screen != null) net.minecraft.client.Minecraft.getInstance().screen.renderTooltip(graphics, font.split(hint, 140), mouseX, mouseY);')
    if name == 'EditRouteScreenMixin':
        # MTR 3 draws the long announcements label at y=106. Leave it a full line,
        # and wrap the station heading above the first editable station number.
        src = src.replace('LinePowerSupplyControl(route.id, supplyX, 104,', 'LinePowerSupplyControl(route.id, supplyX, 116,')
        src = src.replace('STATION_ROW_START = 180', 'STATION_ROW_START = 192')
        src, count = re.subn(r'drawString\(graphics, font, font\.plainSubstrByWidth\(header, width - left - 16\),\s*left, (\w+)\$stationStart\(\) - 18, 0xFFFFFFFF\);',
                             r'font.drawWordWrap(new net.minecraft.network.chat.TextComponent(header), left, \1$stationStart() - 24, width - left - 16, 0xFFFFFFFF);', src)
        if count != 1:
            raise ValueError('Expected one route station heading')
    if name == 'BranchPreferenceControl':
        src = src.replace('import net.minecraft.client.gui.components.Tooltip;\n', '')
        src = src.replace('Tooltip.create(hint(choice))', 'Minecraft.getInstance().font.split(hint(choice), 180)')
    if name == 'ExpressControl':
        src = src.replace('import net.minecraft.client.gui.components.Tooltip;\n', '')
        src = re.sub(r'Tooltip.create\((.+)\)\)', r'net.minecraft.client.Minecraft.getInstance().font.split(\1, 180))', src)
    if name == 'LinePowerSupplyControl':
        # Vanilla 1.18 buttons do not scroll long captions. Keep the selected value visible.
        src = src.replace('button = CycleButton.', 'var builder = CycleButton.')
        src = src.replace('.withInitialValue(StationCodeClient.powerSupply(routeId))', """.withInitialValue(StationCodeClient.powerSupply(routeId));
        var font = net.minecraft.client.Minecraft.getInstance().font;
        for (var option : LinePowerSupply.values()) {
            var title = new net.minecraft.network.chat.TranslatableComponent("gui.hibarirail.power_supply");
            if (font.width(title.append(": ").append(new net.minecraft.network.chat.TranslatableComponent(option.translationKey()))) > width - 8) {
                builder.displayOnlyValue();
                break;
            }
        }
        button = builder""")
        src = src.replace('import net.minecraft.client.gui.components.Tooltip;', '')
        src = re.sub(r'\t\tbutton.setTooltip\(Tooltip.create\((.*)\)\);', '', src)
        src = src.replace('.create(x, y, width, 20,', '.withTooltip(value -> java.util.List.of(new net.minecraft.network.chat.TranslatableComponent("gui.hibarirail.power_supply_hint").getVisualOrderText()))\n\t\t\t\t.create(x, y, width, 20,')
    if loader == 'forge':
        src = src.replace('net.minecraftforge.client.event.ModelEvent;', 'net.minecraftforge.client.event.ModelRegistryEvent;')
        src = src.replace('ModelEvent.RegisterAdditional', 'ModelRegistryEvent')
        src = src.replace('ClientPlayerNetworkEvent.LoggingOut', 'ClientPlayerNetworkEvent.LoggedOutEvent')
        if name == 'ForgeLegacyItemMigration':
            src = src.replace('EntityJoinLevelEvent', 'EntityJoinWorldEvent').replace('event.getLevel()', 'event.getWorld()')
            src = src.replace('event.getEntity().level()', 'event.getPlayer().level')
            src = src.replace('event.getEntity() instanceof ServerPlayer', 'event.getPlayer() instanceof ServerPlayer')
        if name == 'HibariRailworksFacilities':
            src = src.replace('import net.minecraftforge.registries.RegisterEvent;', 'import dev.hibari.forge.FacilityRegistration;')
            src = src.replace('import net.minecraft.core.registries.Registries;', '')
            src = src.replace('RegisterEvent ', 'Registry<?> ').replace('Registries.', 'Registry.')
            src = src.replace('.getRegistryKey()', '').replace('currentEvent.equals(registry.key())', 'currentEvent.equals(registry)')
            src = src.replace('bus.addListener(HibariRailworksFacilities::onRegister)', 'FacilityRegistration.listen(bus, HibariRailworksFacilities::onRegister)')
            start = src.index('\n', src.index('private static <T> void defer('))
            src = src[:start] + '\n\t\tif (currentEvent == registry) FacilityRegistration.register(registry, id, value);' + src[src.index('\n\t}', start):]
        if name in ('ForgeDisplayNetwork', 'ForgeDoorLampNetwork'):
            src = src.replace('event.getEntity()', 'event.getPlayer()')
            src = src.replace('event.getServer()', 'net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer()')
        src = src.replace('bus.addListener(ForgeYmtrFontPack::addPack);', '')
        if name == 'ForgeDisplayNetwork':
            src = src.replace('event.getLevel()', 'event.getWorld()')
            src = route_edits(src)
        if name == 'ForgeDoorClient':
            src = src.replace('Stage.AFTER_ENTITIES', 'Stage.AFTER_CUTOUT_BLOCKS')
            # Forge 40 has no after-block-entities event. Flush before glass (DoorBatchMixin).
            src, count = re.subn(r'^.*Stage\.AFTER_BLOCK_ENTITIES.*PsdRenderBatch\.finish\(\).*\n', '', src, flags=re.M)
            if count != 1:
                raise ValueError('Expected one Forge door batch flush')
            src = src.replace('event::register', 'net.minecraftforge.client.model.ForgeModelBakery::addSpecialModel')
            src = src.replace('event.register(', 'net.minecraftforge.client.model.ForgeModelBakery.addSpecialModel(')
    if name in ('LinePowerSupplyRuntimeChecks', 'GuangzhouWaistPowerRuntimeChecks'):
        src = src.replace('switch (stage) {', 'MtrTestWorld.confirm(client, world);\n\t\t\tswitch (stage) {')
        # Keep the real editor and door assertions, replacing only test setup APIs.
        src = re.sub(r'import .*\.(WorldDataConfiguration|WorldOptions|WorldPresets);\n', '', src)
        src = re.sub(r'^.*AccessibilityOnboardingScreen.*\n', '', src, flags=re.M)
        src = re.sub(r'client\.createWorldOpenFlows\(\)\.createFreshLevel\(world,.*?createWorldDimensions\(\)\);',
                     'MtrTestWorld.create(client, world);', src, flags=re.S)
        src = src.replace('client.createWorldOpenFlows().loadLevel(new TitleScreen(), world)', 'client.loadLevel(world)')
        src = src.replace('player().serverLevel()', 'player().getLevel()').replace('railway.getRailsMap()', 'MtrTestWorld.rails(railway)')
        src = re.sub(r'(button|selector\(\))\.get([XY])\(\)', lambda m: m[1] + '.' + m[2].lower(), src)
        src = src.replace('box.setFocused(', 'box.setFocus(')
        src = re.sub(r'client\.options\.(renderDistance|simulationDistance|fov)\(\).set\((\d+)\)', r'client.options.\1 = \2', src)
    src = runtime_checks(name, src, loader)
    return rendering(name, src, loader)


def runtime_checks(name, src, loader):
    if name == 'LinePowerSupplyRuntimeChecks' and loader == 'forge':
        marker = 'StationCodes.get(level).setLineCode(ORIGINAL_COLOR, "A1");'
        if src.count(marker) != 1:
            raise ValueError('Expected one test route initialization')
        src = src.replace(marker, marker + '\n\t\tMtrRecolorChecks.run(player(), route(A), STATION, NEW_COLOR);'
                          + '\n\t\tcheck(true, "edits_before_native_recolor");')
    if name == 'GuangzhouWaistPowerRuntimeChecks':
        if src.count('case 16 -> {') != 1:
            raise ValueError('Expected one final waist-power stage')
        src = src.replace('case 16 -> {', """case 16 -> {
                    MtrDoorChecks.creative(); check(true, "creative_facilities");
                    server(() -> MtrDoorChecks.place(player())); advance();
                }
                case 17 -> {
                    if (!ready(50)) return;
                    MtrDoorChecks.verify(client.level, true); check(true, "six_styles_placed_and_powered"); capture("six-open.png");
                    server(() -> {
                        var level = player().getLevel();
                        MtrDoorChecks.control(level, 0); MtrDoorChecks.verify(level, true);
                        check(true, "redstone_overrides_mtr_close"); MtrDoorChecks.lock(level, true);
                    }); advance();
                }
                case 18 -> {
                    if (!ready(40)) return;
                    MtrDoorChecks.verify(client.level, false); check(true, "lock_closes_both_leaves"); capture("six-closed.png");
                    server(() -> {
                        var level = player().getLevel(); MtrDoorChecks.lock(level, false);
                        MtrDoorChecks.control(level, BlockPSDAPGDoorBase.MAX_OPEN_VALUE);
                    }); advance();
                }
                case 19 -> {
                    if (!ready(40)) return;
                    MtrDoorChecks.verify(client.level, true); check(true, "mtr_open_synced");
                    server(() -> MtrDoorChecks.control(player().getLevel(), 0)); advance();
                }
                case 20 -> {
                    if (!ready(40)) return;
                    MtrDoorChecks.verify(client.level, false); check(true, "mtr_close_synced");""")
    return src


def rendering(name, src, loader):
    src = src.replace('import com.mojang.math.Axis;', 'import com.mojang.math.Vector3f;').replace('Axis.YP.', 'Vector3f.YP.')
    src = src.replace('.orElseThrow().open()', '.getInputStream()')
    src = re.sub(r'Minecraft.getInstance\(\).getResourceManager\(\).getResourceOrThrow\((\w+)\).openAsReader\(\)',
                 r'new java.io.InputStreamReader(Minecraft.getInstance().getResourceManager().getResource(\1).getInputStream(), java.nio.charset.StandardCharsets.UTF_8)', src)
    if name == 'PsdClientResources':
        src = src.replace('if (!id.getNamespace().equals("hibarirail")) return false;', '')
        src = src.replace('String path = id.getPath();', 'String path = id;')
        src = src.replace('}).keySet());', '}).stream().filter(location -> location.getNamespace().equals("hibarirail")).toList());')
    if name == 'DoorLeafMesh':
        src = src.replace('org.joml.Vector3f', 'com.mojang.math.Vector3f;\nimport com.mojang.math.Vector4f')
        src = src.replace('Vector3f position = new Vector3f()', 'Vector4f position = new Vector4f()')
        src = src.replace('!state.hasOffsetFunction()', 'state.getOffset(level, pos).equals(net.minecraft.world.phys.Vec3.ZERO)')
        src = src.replace('pose.normal().transform(dir.getStepX(), dir.getStepY(), dir.getStepZ(), normal);',
                          'normal.set(dir.getStepX(), dir.getStepY(), dir.getStepZ());\n\t\t\tnormal.transform(pose.normal());')
        src = src.replace('pose.pose().transformPosition(v[i], v[i + 1], v[i + 2], position);',
                          'position.set(v[i], v[i + 1], v[i + 2], 1);\n\t\t\t\tposition.transform(pose.pose());')
        src = re.sub(r'(normal|position)\.([xyz])\b', r'\1.\2()', src)
    if name == 'PsdRenderBatch':
        src = src.replace('final class PsdRenderBatch', 'public final class PsdRenderBatch')
        src = src.replace('static void finish()', 'public static void finish()')
        src = src.replace('layer.end(builder, RenderSystem.getVertexSorting())', 'layer.end(builder, 0, 0, 0)')
    if name in ('MtrDoorRenderer', 'LanzhouPsdTopRenderer'):
        src = re.sub(r'(\w+)\.getOpenValue\(\)', r'((dev.hibari.mixin.mtr.DoorAccessor) (Object) \1).hibarirail$open()', src)
    if '.getModelManager()' in src:
        src = re.sub(r'(minecraft|mc|Minecraft\.getInstance\(\))\.getModelManager\(\)\s*\.getModel\(([^)]+)\)',
                     r'((dev.hibari.client.mixin.DoorModelAccessor) \1.getModelManager()).hibarirail$models().getOrDefault(\2, \1.getModelManager().getMissingModel())', src)
    if name == 'IndigoPlatformArrowMixin':
        # Indigo 1.18 reports whether it emitted any geometry. Preserve that result on redirect.
        src = src.replace('callback.CallbackInfo;', 'callback.CallbackInfoReturnable;')
        src = src.replace('CallbackInfo ci)', 'CallbackInfoReturnable<Boolean> ci)')
        src = src.replace('((TerrainRenderContext)', 'ci.setReturnValue(((TerrainRenderContext)')
        src = src.replace('cleanModel, poseStack);\n\t\tci.cancel();', 'cleanModel, poseStack));')
    if name == 'YmtrClientInitializer':
        # BEFORE_DEBUG_RENDER in 1.18 still has the camera matrix on the model-view stack.
        src, count = re.subn(r'^.*WorldRenderEvents\.BEFORE_DEBUG_RENDER.*PsdRenderBatch\.finish\(\).*\n', '', src, flags=re.M)
        if count != 1:
            raise ValueError('Expected one Fabric door batch flush')
        src = src.replace('net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin', 'net.fabricmc.fabric.api.client.model.ModelLoadingRegistry')
        src = src.replace('context::addModels', 'output')
        src = src.replace('ModelLoadingPlugin.register(context -> {', 'ModelLoadingRegistry.INSTANCE.registerModelProvider((manager, output) -> {')
        src = re.sub(r'context.addModels\((.*?)\);', r'java.util.List.of(\1).forEach(output);', src, flags=re.S)
        start = src.index('\t\t\tcontext.modifyModelAfterBake')
        src = src[:start] + src[src.index('\n\t\t});', start):]
    return src


def route_edits(src):
    hooks = {
        'private static final StationCodeService CODES': 'private static final MtrRouteEdits ROUTE_EDITS = new MtrRouteEdits();\n\tprivate static final StationCodeService CODES',
        'CODES.clear();': 'ROUTE_EDITS.clear();\n\t\tCODES.clear();',
        'if (event.phase == TickEvent.Phase.END) CODES.flush(': 'if (event.phase != TickEvent.Phase.END) return;\n\t\tROUTE_EDITS.flush();\n\t\tCODES.flush(',
        'CODES.update(player, edit.station(), edit.id(), edit.color(), edit.value())': 'ROUTE_EDITS.update(CODES, player, edit)',
        'CODES.updateBatch(player, edit.routeId(), edit.color(), edit.changes())': 'ROUTE_EDITS.updateBatch(CODES, player, edit)',
    }
    for old, new in hooks.items():
        if src.count(old) != 1:
            raise ValueError(f'Expected one Forge route edit hook: {old}')
        src = src.replace(old, new)
    return src


def fixture(name, src, version):
    if version == '1.17.1' and name == 'MtrTestWorld':
        src = src.replace('client.options.simulationDistance = 6;', '').replace('builtinCopy()', 'builtin()')
        src = src.replace('var structures = access.registryOrThrow(Registry.STRUCTURE_SET_REGISTRY);', 'var biomes = access.registryOrThrow(Registry.BIOME_REGISTRY);')
        src = src.replace('structures, FlatLevelGeneratorSettings.getDefault(access.registryOrThrow(Registry.BIOME_REGISTRY), structures)', 'FlatLevelGeneratorSettings.getDefault(biomes)')
        src = src.replace('makeDefault(access)', 'makeDefault(access.registryOrThrow(Registry.DIMENSION_TYPE_REGISTRY), biomes, access.registryOrThrow(Registry.NOISE_GENERATOR_SETTINGS_REGISTRY))')
    if version == '1.19.4':
        if name == 'MtrTestWorld':
            src = src[:src.index('static void create')] + src[src.index('@SuppressWarnings'):]
            src = re.sub(r'import .*\.(TranslatableComponent|WorldGenSettings);\n', '', src)
            src = src.replace('new TranslatableComponent(', 'net.minecraft.network.chat.Component.translatable(')
        if name == 'MtrDoorChecks':
            src = src.replace('for (var tab : CreativeModeTab.TABS)', """var client = net.minecraft.client.Minecraft.getInstance();
        net.minecraft.world.item.CreativeModeTabs.tryRebuildTabContents(client.level.enabledFeatures(), true, client.level.registryAccess());
        for (var tab : net.minecraft.world.item.CreativeModeTabs.allTabs())""")
            src = src.replace('var items = NonNullList.<ItemStack>create();', 'var items = new java.util.ArrayList<>(tab.getDisplayItems());').replace('tab.fillItemList(items);', '')
    return src


def newer(name, src, loader):
    if name.endswith('RuntimeChecks'):
        src = runtime_checks(name, src, loader).replace('player().serverLevel()', 'player().getLevel()')
        src = src.replace('railway.getRailsMap()', 'MtrTestWorld.rails(railway)')
        src = src.replace('switch (stage) {', 'MtrTestWorld.confirm(client, world); switch (stage) {')
    if name == 'PsdRenderBatch':
        src = src.replace('layer.end(builder, RenderSystem.getVertexSorting())', 'layer.end(builder, 0, 0, 0)')
    if name == 'SwingEmergencyDoorBlock':
        src = src.replace('private static final int SYNC', '@Override\n\tpublic PushReaction getPistonPushReaction(BlockState state) { return PushReaction.BLOCK; }\n\n\tprivate static final int SYNC')
    if name == 'ForgeCreativeTabs':
        tabs = src[src.index('TABS.register("'):src.index('private ForgeCreativeTabs()')]
        tabs = tabs.replace('TABS.register("', 'event.registerCreativeModeTab(new net.minecraft.resources.ResourceLocation("hibarirail", "')
        tabs = tabs.replace('", () -> CreativeModeTab.builder()', '"), builder -> builder').replace('.build());', ');')
        src = src[:src.index('private static final DeferredRegister')] + 'private static void tabs(net.minecraftforge.event.CreativeModeTabEvent.Register event) {\n\t\t' + tabs + src[src.index('private ForgeCreativeTabs()'):]
        src = src.replace('TABS.register(bus);', 'bus.addListener(ForgeCreativeTabs::tabs);')
    if name == 'HibariRailworksCreativeTabs':
        src = src.replace('FabricItemGroup.builder()', 'FabricItemGroup.builder(new ResourceLocation(HibariRailworksMod.MOD_ID, id))')
        src = src.replace('Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, new ResourceLocation(HibariRailworksMod.MOD_ID, id), builder', 'builder').replace('.build());', '.build();')
    src = src.replace('player.serverLevel()', 'player.getLevel()').replace('user.serverLevel()', 'user.getLevel()')
    src = src.replace('.level()', '.level').replace('Properties.of()', 'Properties.of(net.minecraft.world.level.material.Material.METAL)')
    src = src.replace('.pushReaction(PushReaction.BLOCK)', '')
    src = src.replace('net.minecraft.client.gui.GuiGraphics', 'com.mojang.blaze3d.vertex.PoseStack').replace('GuiGraphics', 'PoseStack')
    if 'PoseStack' in src:
        src = re.sub(r'graphics[.](drawString|drawCenteredString|fill)[(]', lambda match: 'net.minecraft.client.gui.GuiComponent.' + match[1] + '(graphics, ', src)
    src = src.replace('graphics.renderTooltip(font, ', 'net.minecraft.client.Minecraft.getInstance().screen.renderTooltip(graphics, ')
    if name in ('MtrDoorRenderer', 'LanzhouPsdTopRenderer'):
        src = re.sub(r'(\w+)\.getOpenValue\(\)', r'((dev.hibari.mixin.mtr.DoorAccessor) (Object) \1).hibarirail$open()', src)
    if name == 'ForgeDisplayNetwork':
        src = route_edits(src)
    return src.replace('bus.addListener(ForgeYmtrFontPack::addPack);', '')


def older(name, src):
    if name.endswith('RuntimeChecks'):
        src = src.replace('client.options.simulationDistance = 6;', '')
    src = src.replace('net.minecraftforge.network.', 'net.minecraftforge.fmllegacy.network.')
    src = src.replace('net.minecraftforge.server.ServerLifecycleHooks', 'net.minecraftforge.fmllegacy.server.ServerLifecycleHooks')
    src = src.replace('net.minecraftforge.event.server.', 'net.minecraftforge.fmlserverevents.')
    for event in ('ServerAboutToStartEvent', 'ServerStoppedEvent'):
        src = src.replace(event, 'FML' + event)
    if name == 'ForgeDoorClient':
        src = src.replace('ForgeModelBakery', 'ModelLoader').replace('import net.minecraftforge.client.event.RenderLevelStageEvent;', '')
        src = src.replace('RenderLevelStageEvent stage', 'TickEvent.RenderTickEvent frame')
        src = src.replace('stage.getStage() == RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS', 'frame.phase == TickEvent.Phase.START')
        src = src.replace('PsdRenderBatch.begin(stage.getFrustum())', 'PsdRenderBatch.begin(null)')
    if name == 'IndigoPlatformArrowMixin':
        src = src.replace('tessellateBlock', 'tesselateBlock')
    src = src.replace('import com.mojang.logging.LogUtils;', 'import org.slf4j.LoggerFactory;')
    src = src.replace('LogUtils.getLogger()', 'LoggerFactory.getLogger(' + name + '.class)')
    src = src.replace('.scheduleTick(pos, Fluids.WATER', '.getLiquidTicks().scheduleTick(pos, Fluids.WATER')
    src = src.replace('level.scheduleTick(', 'level.getBlockTicks().scheduleTick(')
    src = src.replace('getCurrentVersion().getDataVersion().getVersion()', 'getCurrentVersion().getWorldVersion()')
    src = src.replace('getStorageFolder(level.dimension(), root)', 'getStorageFolder(level.dimension(), root.toFile()).toPath()')
    for pos in ('pos', 'anchor'):
        src = src.replace(pos + '.distToCenterSqr(', 'net.minecraft.world.phys.Vec3.atCenterOf(' + pos + ').distanceToSqr(')
    if name == 'HibariRailworksBlocks':
        src = re.sub(r'(return new StairBlock.*)[;]', r'\1 {};', src)
    src = src.replace('JsonParser.parseString(', 'new JsonParser().parse(')
    src = src.replace('JsonParser.parseReader(', 'new JsonParser().parse(')
    if name.endswith('Regression'):
        src = re.sub(r'(first[(]cube[)]|[a-zA-Z]+)[.]deepCopy[(][)]', lambda match: 'new JsonParser().parse(' + match[1] + '.toString()).getAsJsonObject()', src)
    if name in ('DoorWaistGeometry', 'GlassWaistLayout') or name.endswith('Regression'):
        src = src.replace('.keySet()', '.entrySet().stream().map(java.util.Map.Entry::getKey).collect(java.util.stream.Collectors.toSet())')
    return src


def generate(loader, target, version):
    generated = set()
    for source in ('main', 'client', 'test'):
        output = target / ('main' if loader == 'forge' and source == 'client' else source)
        for project in ('common', loader):
            base = Path(project) / 'src'
            root = base / source / 'java'
            for path in root.rglob('*.java'):
                relative = path.relative_to(root)
                if path.stem == 'ForgeYmtrFontPack' or 'sodium' in relative.parts or (path.stem.endswith('RuntimeChecks') and path.stem not in ('LinePowerSupplyRuntimeChecks', 'GuangzhouWaistPowerRuntimeChecks')):
                    continue  # integration fixtures target the 1.20.1 test client
                if version != '1.19.4' and ((base / '1.18.2' / 'java' / relative).exists() or (base / '1.18.2' / 'client' / relative).exists()):
                    continue
                destination = output / relative
                transform = newer if version == '1.19.4' else translate
                text = transform(path.stem, path.read_text('utf-8'), loader)
                if version == '1.17.1':
                    text = older(path.stem, text)
                destination.parent.mkdir(parents=True, exist_ok=True)
                destination.write_text(text, encoding='utf-8', newline='\n')
                generated.add(destination)
    if version != '1.18.2':
        for project in ('common', loader):
            for folder in ('java', 'client', 'test'):
                root = Path(project) / 'src/1.18.2' / folder
                for path in root.rglob('*.java'):
                    if folder != 'test' and version == '1.19.4' and path.stem not in ('TrainApi', 'DoorAccessor', 'TrainAccessor', 'SidingAccessor', 'MtrRouteEdits'):
                        continue
                    destination = target / ('test' if folder == 'test' else 'client' if folder == 'client' and loader == 'fabric' else 'main') / path.relative_to(root)
                    text = path.read_text('utf-8')
                    if folder == 'test':
                        text = fixture(path.stem, text, version)
                    if version == '1.17.1':
                        text = text.replace('MinecraftForgeClient.getRenderType()', 'MinecraftForgeClient.getRenderLayer()')
                    destination.parent.mkdir(parents=True, exist_ok=True)
                    destination.write_text(text, encoding='utf-8', newline='\n')
                    generated.add(destination)
    for stale in target.rglob('*.java'):
        if stale not in generated:
            stale.unlink()


if __name__ == '__main__':
    generate(sys.argv[1], Path(sys.argv[2]), sys.argv[3] if len(sys.argv) > 3 else '1.18.2')
