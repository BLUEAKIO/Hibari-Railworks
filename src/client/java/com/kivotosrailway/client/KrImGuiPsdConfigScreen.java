package com.kivotosrailway.client;

import com.kivotosrailway.KrLanzhouPsdGlassBlock;
import com.kivotosrailway.KrPsdDisplayData;
import com.kivotosrailway.KrPsdDisplayNetworking;
import com.kivotosrailway.KrPsdDisplayStyle;
import com.kivotosrailway.KrPsdDoorGroup;
import com.kivotosrailway.KrPsdServiceResolver;
import com.kivotosrailway.KrTokyuPsdGlassBlock;
import imgui.ImGui;
import imgui.flag.ImGuiCond;
import imgui.type.ImString;
import mtr.block.BlockPSDTop;
import mtr.client.ClientData;
import mtr.data.Platform;
import mtr.data.Route;
import mtr.data.Station;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/** UI only: in-world platform-door textures remain with their original renderers. */
final class KrImGuiPsdConfigScreen extends KrImGuiScreen {
	private final KrPsdDisplayStyle style;
	private final ResourceKey<Level> openedDimension;
	private final Station station;
	private final Platform platform;
	private final Direction front;
	private final BlockPos topPos;
	private final KrPsdDisplayData.Scope scope;
	private KrPsdDoorGroup.Range groupRange;
	private boolean groupMode;
	private boolean initializedDraft;
	private boolean baseManual;
	private List<Long> baseRouteIds = List.of();
	private Map<Long, KrPsdDisplayData.ServiceMeta> baseMetadata = Map.of();
	private long baseRevision;
	private boolean manual;
	private final List<Long> selectedRouteIds = new ArrayList<>();
	private final Map<Long, KrPsdDisplayData.ServiceMeta> metadata = new HashMap<>();
	private int cacheRevision;
	private Long repairingRouteId;
	private boolean saving;
	private String notice = "";
	private boolean showSelected;
	private final ImString search = new ImString(80);
	private Long editingMeta;
	private MetaDraft metaDraft;
	private KrPsdDisplayData.Config previewDraft;
	private int previewPage;
	private int previewFaceWidth;
	private int previewFaceHeight;

	KrImGuiPsdConfigScreen(KrPsdDisplayStyle style, Station station, Platform platform,
			Direction front, BlockPos topPos) {
		super(Component.translatable("gui.hibarirail.psd_config"));
		this.style = style;
		this.openedDimension = Minecraft.getInstance().level == null ? null : Minecraft.getInstance().level.dimension();
		this.station = station;
		this.platform = platform;
		this.front = front;
		this.topPos = topPos.immutable();
		this.scope = new KrPsdDisplayData.Scope(style, station.id, platform.id, front);
	}

	@Override
	protected void init() {
		KrPsdDisplayClient.request();
		KrStationCodeClient.request();
		groupRange = KrPsdDisplayClient.groupRange(scope, topPos);
		if (!initializedDraft && KrPsdDisplayClient.isReady()) loadDraft();
	}

	private void loadDraft() {
		if (!KrPsdDisplayClient.isReady()) return;
		final KrPsdDisplayData.Config config = groupMode && groupRange != null
				? KrPsdDisplayClient.getGroup(new KrPsdDisplayData.GroupScope(scope, groupRange))
				: KrPsdDisplayClient.get(scope);
		baseManual = config.manual();
		baseRouteIds = config.routeIds();
		baseMetadata = config.metadata();
		baseRevision = config.revision();
		manual = baseManual;
		selectedRouteIds.clear();
		selectedRouteIds.addAll(baseRouteIds);
		metadata.clear();
		metadata.putAll(baseMetadata);
		initializedDraft = true;
		cacheRevision = KrPsdDisplayClient.revision();
		repairingRouteId = null;
		editingMeta = null;
		saving = false;
		notice = "";
	}

	private boolean dirty() {
		return manual != baseManual || !Objects.equals(manual ? selectedRouteIds : List.of(),
				baseManual ? baseRouteIds : List.of()) || !Objects.equals(metadata, baseMetadata);
	}

	@Override
	protected void renderImGui() {
		if (minecraft.level == null || !minecraft.level.dimension().equals(openedDimension)) {
			minecraft.setScreen(null);
			return;
		}
		if ((groupRange == null || groupRange.length() < 2) && KrPsdDisplayClient.isReady())
			groupRange = KrPsdDisplayClient.groupRange(scope, topPos);
		if (!initializedDraft && KrPsdDisplayClient.isReady()) loadDraft();
		if (initializedDraft && cacheRevision != KrPsdDisplayClient.revision() && !saving) {
			cacheRevision = KrPsdDisplayClient.revision();
			if (!dirty()) loadDraft();
			else if ((groupMode && groupRange != null
					? KrPsdDisplayClient.getGroup(new KrPsdDisplayData.GroupScope(scope, groupRange))
					: KrPsdDisplayClient.get(scope)).revision() != baseRevision)
				notice = tr("gui.hibarirail.psd_conflict");
		}
		ImGui.setNextWindowSize(Math.min(760, Math.max(240, ImGui.getIO().getDisplaySizeX() - 24)),
				Math.min(610, Math.max(200, ImGui.getIO().getDisplaySizeY() - 24)), ImGuiCond.FirstUseEver);
		if (ImGui.begin(title.getString())) {
			if (previewDraft != null) drawPreview();
			else if (editingMeta == null) drawConfig();
			else drawMeta();
		}
		ImGui.end();
	}

	private void drawConfig() {
		ImGui.text(tr("gui.hibarirail.psd_style_" + style.id()) + "  |  "
				+ station.name.split("\\|", 2)[0] + "  |  " + platform.name);
		ImGui.text(tr("gui.hibarirail.psd_face",
				tr("gui.hibarirail.psd_face_" + front.getName())));
		ImGui.text(tr("gui.hibarirail.psd_target_position",
				topPos.getX(), topPos.getY(), topPos.getZ()));
		final boolean ready = initializedDraft && KrPsdDisplayClient.isReady();
		final boolean editable = ready && ClientData.hasPermission() && !saving;
		final List<Route> candidates = candidates();
		final Set<Long> candidateIds = candidates.stream().map(route -> route.id).collect(Collectors.toSet());
		final long invalid = selectedRouteIds.stream().filter(id -> !candidateIds.contains(id)).count();
		final List<Long> enabledIds = selectedRouteIds.stream()
				.filter(id -> metadata.getOrDefault(id, KrPsdDisplayData.ServiceMeta.DEFAULT).enabled()).toList();
		final int shown = KrPsdMultiServiceTextureCache.visibleCount(faceHeight(), enabledIds.size());
		final boolean definitionsValid = KrPsdDisplayData.definitionsConsistent(selectedRouteIds, metadata);
		final boolean collision = manual && !KrPsdServiceResolver.displayCollision(selectedRouteIds.stream()
				.map(ClientData.DATA_CACHE.routeIdMap::get).filter(Objects::nonNull).toList(),
				platform.id, ClientData.DATA_CACHE, metadata, KrStationCodeClient::routeServiceName).isEmpty();
		final boolean valid = !manual || invalid == 0 && enabledIds.size() <= shown && definitionsValid && !collision;
		if (!ready) ImGui.text(tr("gui.hibarirail.psd_not_ready"));
		else if (!ClientData.hasPermission()) ImGui.text(tr("gui.hibarirail.console_read_only"));
		ImGui.beginDisabled(!editable);
		if (ImGui.button(tr(manual ? "gui.hibarirail.psd_manual"
				: groupMode ? "gui.hibarirail.psd_inherit" : "gui.hibarirail.psd_auto"))) {
			if (manual) {
				manual = false;
				selectedRouteIds.clear();
				metadata.clear();
			} else {
				manual = true;
				if (groupMode) {
					final KrPsdDisplayData.Config inherited = KrPsdDisplayClient.get(scope);
					selectedRouteIds.addAll(inherited.routeIds());
					metadata.putAll(inherited.metadata());
				}
			}
			notice = "";
		}
		ImGui.endDisabled();
		ImGui.sameLine();
		ImGui.beginDisabled(!ready || saving || dirty() || groupRange == null || groupRange.length() <= 1);
		if (ImGui.button(tr(groupMode ? "gui.hibarirail.psd_edit_platform"
				: "gui.hibarirail.psd_edit_group"))) {
			groupMode = !groupMode;
			loadDraft();
		}
		ImGui.endDisabled();
		ImGui.text(tr(groupMode ? "gui.hibarirail.psd_group_scope"
				: "gui.hibarirail.psd_platform_scope") + "  |  "
				+ (groupRange == null ? 1 : groupRange.length()));
		if (dirty()) ImGui.text(tr("gui.hibarirail.psd_unsaved"));
		ImGui.separator();
		if (ImGui.button(tr(showSelected ? "gui.hibarirail.psd_show_candidates"
				: "gui.hibarirail.psd_show_selected", selectedRouteIds.size()))) {
			showSelected = !showSelected;
			repairingRouteId = null;
		}
		ImGui.sameLine();
		ImGui.beginDisabled(!ready);
		if (ImGui.button(tr("gui.hibarirail.psd_preview_title"))) openPreview();
		ImGui.endDisabled();
		ImGui.sameLine();
		ImGui.beginDisabled(!editable || !manual || selectedRouteIds.isEmpty());
		if (ImGui.button(tr("gui.hibarirail.psd_clear_selection"))) {
			selectedRouteIds.clear();
			metadata.clear();
		}
		ImGui.endDisabled();
		ImGui.sameLine();
		ImGui.beginDisabled(!editable || (groupMode ? !manual
				: !valid || KrPsdDisplayClient.activeGroupCount(scope) == 0));
		if (ImGui.button(tr(groupMode ? "gui.hibarirail.psd_inherit"
				: "gui.hibarirail.psd_batch_apply", KrPsdDisplayClient.activeGroupCount(scope)))) {
			if (groupMode) {
				manual = false;
				selectedRouteIds.clear();
				metadata.clear();
			} else save(true);
		}
		ImGui.endDisabled();
		ImGui.inputText(tr("gui.hibarirail.psd_search_routes"), search);
		ImGui.separator();
		final String filter = search.get().trim().toLowerCase(Locale.ROOT);
		final List<Long> rows = showSelected ? selectedRouteIds.stream().filter(id -> matches(id, filter)).toList()
				: candidates.stream().map(route -> route.id).filter(id -> matches(id, filter)).toList();
		if (rows.isEmpty()) ImGui.text(tr(showSelected ? "gui.hibarirail.psd_no_selected"
				: filter.isBlank() ? "gui.hibarirail.psd_no_services" : "gui.hibarirail.psd_no_matches"));
		for (long id : rows) drawRouteRow(id, editable, candidateIds);
		ImGui.separator();
		if (!notice.isBlank()) ImGui.textWrapped(notice);
		if (invalid > 0) ImGui.text(tr("gui.hibarirail.psd_invalid_selection_count", invalid));
		else if (!definitionsValid) ImGui.text(tr("gui.hibarirail.psd_group_conflict"));
		else if (collision) ImGui.text(tr("gui.hibarirail.psd_ambiguous"));
		else if (enabledIds.size() > shown) ImGui.text(tr("gui.hibarirail.psd_preview_overflow",
				enabledIds.size(), shown));
		ImGui.beginDisabled(!editable || !dirty() || !valid);
		if (ImGui.button(tr("gui.hibarirail.console_save"))) save(false);
		ImGui.endDisabled();
		ImGui.sameLine();
		ImGui.beginDisabled(!ready || !dirty() || saving);
		if (ImGui.button(tr("gui.hibarirail.psd_discard"))) loadDraft();
		ImGui.endDisabled();
		ImGui.sameLine();
		if (ImGui.button(tr("gui.cancel"))) onClose();
	}

	private void drawRouteRow(long id, boolean editable, Set<Long> candidateIds) {
		final Route route = ClientData.DATA_CACHE.routeIdMap.get(id);
		final int selectedIndex = selectedRouteIds.indexOf(id);
		final String name = KrStationCodeClient.routeServiceName(id);
		final String label = (selectedIndex < 0 ? "[ ] " : "[" + (selectedIndex + 1) + "] ")
				+ (route == null ? tr("gui.hibarirail.psd_invalid_service")
				: directionFromHere(route) + "  |  "
				+ (name.isBlank() ? route.name.split("\\|", 2)[0] : name)) + "  #" + id;
		if (showSelected && manual && selectedIndex >= 0) {
			ImGui.beginDisabled(!editable);
			if (ImGui.smallButton(tr("gui.hibarirail.psd_remove") + "##" + id)) choose(id);
			ImGui.endDisabled();
			ImGui.sameLine();
			ImGui.beginDisabled(!editable || selectedIndex == 0);
			if (ImGui.smallButton(tr("gui.hibarirail.psd_move_up") + "##" + id))
				Collections.swap(selectedRouteIds, selectedIndex, selectedIndex - 1);
			ImGui.endDisabled();
			ImGui.sameLine();
			ImGui.beginDisabled(!editable || selectedIndex >= selectedRouteIds.size() - 1);
			if (ImGui.smallButton(tr("gui.hibarirail.psd_move_down") + "##" + id))
				Collections.swap(selectedRouteIds, selectedIndex, selectedIndex + 1);
			ImGui.endDisabled();
			ImGui.sameLine();
			ImGui.beginDisabled(!editable);
			if (ImGui.smallButton(tr(route == null || !candidateIds.contains(id)
					? "gui.hibarirail.psd_repair" : "gui.hibarirail.psd_edit_meta") + "##" + id)) {
				if (route == null || !candidateIds.contains(id)) {
					repairingRouteId = id;
					showSelected = false;
					search.set("");
					notice = tr("gui.hibarirail.psd_choose_replacement", id);
				} else {
					editingMeta = id;
					metaDraft = new MetaDraft(metadata.getOrDefault(id, KrPsdDisplayData.ServiceMeta.DEFAULT));
				}
			}
			ImGui.endDisabled();
			ImGui.sameLine();
			ImGui.text(label);
		} else {
			ImGui.beginDisabled(!editable || !manual);
			if (ImGui.selectable(label + "##psd" + id)) choose(id);
			ImGui.endDisabled();
		}
	}

	private void choose(long id) {
		if (repairingRouteId != null) {
			final int oldIndex = selectedRouteIds.indexOf(repairingRouteId);
			if (selectedRouteIds.contains(id)) {
				notice = tr("gui.hibarirail.psd_replacement_duplicate");
				return;
			}
			if (oldIndex >= 0) {
				selectedRouteIds.set(oldIndex, id);
				final var previous = metadata.remove(repairingRouteId);
				if (previous != null) metadata.put(id, previous);
			}
			repairingRouteId = null;
			showSelected = true;
		} else if (selectedRouteIds.remove(id)) metadata.remove(id);
		else selectedRouteIds.add(id);
		notice = "";
	}

	private List<Route> candidates() {
		return ClientData.ROUTES.stream()
				.filter(route -> KrPsdServiceResolver.boardingIndex(route, platform.id, ClientData.DATA_CACHE) >= 0)
				.sorted(Comparator.comparing(this::directionFromHere).thenComparingLong(route -> route.id)).toList();
	}

	private String directionFromHere(Route route) {
		final var resolved = KrPsdServiceResolver.resolve(route, platform.id, ClientData.DATA_CACHE);
		return resolved == null ? "#" + route.id : station.name.split("\\|", 2)[0]
				+ " → " + resolved.terminalStop().name().split("\\|", 2)[0];
	}

	private boolean matches(long id, String filter) {
		if (filter.isEmpty() || Long.toString(id).contains(filter)) return true;
		final Route route = ClientData.DATA_CACHE.routeIdMap.get(id);
		if (route == null) return false;
		if (route.name.toLowerCase(Locale.ROOT).contains(filter)
				|| KrStationCodeClient.routeServiceName(id).toLowerCase(Locale.ROOT).contains(filter)
				|| directionFromHere(route).toLowerCase(Locale.ROOT).contains(filter)) return true;
		final int index = KrPsdServiceResolver.boardingIndex(route, platform.id, ClientData.DATA_CACHE);
		if (index < 0) return false;
		if (ClientData.DATA_CACHE.getFormattedRouteDestination(route, index, "")
				.toLowerCase(Locale.ROOT).contains(filter)) return true;
		final int next = KrPsdServiceResolver.nextBoardingIndex(route, index, ClientData.DATA_CACHE);
		final Station nextStation = next < 0 ? null
				: ClientData.DATA_CACHE.platformIdToStation.get(route.platformIds.get(next).platformId);
		return nextStation != null && nextStation.name.toLowerCase(Locale.ROOT).contains(filter);
	}

	private void save(boolean batch) {
		if (!initializedDraft || !KrPsdDisplayClient.isReady() || !ClientData.hasPermission() || saving) return;
		saving = true;
		notice = tr("gui.hibarirail.psd_saving");
		final List<Long> submittedRoutes = manual ? List.copyOf(selectedRouteIds) : List.of();
		final Map<Long, KrPsdDisplayData.ServiceMeta> submittedMetadata = manual ? Map.copyOf(metadata) : Map.of();
		if (!KrPsdDisplayClient.save(scope, baseRevision, manual, submittedRoutes, submittedMetadata,
				groupMode ? topPos : null, batch, (status, revision) -> {
				saving = false;
				if (status == KrPsdDisplayNetworking.OK) {
					if (!manual) {
						selectedRouteIds.clear();
						metadata.clear();
					}
					baseManual = manual;
					baseRouteIds = submittedRoutes;
					baseMetadata = submittedMetadata;
					baseRevision = revision;
					notice = tr("gui.hibarirail.psd_saved");
				} else notice = tr(status == KrPsdDisplayNetworking.CONFLICT
						? "gui.hibarirail.psd_conflict" : status == KrPsdDisplayNetworking.NO_PERMISSION
						? "gui.hibarirail.console_read_only" : status == KrPsdDisplayNetworking.DISCONNECTED
						? "gui.hibarirail.psd_not_ready" : status == KrPsdDisplayNetworking.AMBIGUOUS
						? "gui.hibarirail.psd_ambiguous" : "gui.hibarirail.psd_invalid");
		})) {
			saving = false;
			notice = tr("gui.hibarirail.psd_not_ready");
		}
	}

	private void openPreview() {
		previewDraft = groupMode && !manual ? KrPsdDisplayClient.get(scope)
				: new KrPsdDisplayData.Config(manual, selectedRouteIds, baseRevision, metadata);
		previewPage = 0;
		previewFaceWidth = faceWidth();
		previewFaceHeight = faceHeight();
	}

	private void drawPreview() {
		ImGui.text(tr("gui.hibarirail.psd_preview_title"));
		final List<Route> routes = previewDraft.routeIds().stream()
				.filter(id -> previewDraft.meta(id).enabled())
				.map(ClientData.DATA_CACHE.routeIdMap::get).filter(Objects::nonNull).toList();
		if (!previewDraft.manual()) {
			ImGui.text(tr("gui.hibarirail.psd_preview_auto"));
		} else if (routes.isEmpty()) {
			ImGui.text(tr("gui.hibarirail.psd_preview_empty"));
		} else if (!KrPsdDisplaySelection.needsServiceBoard(routes, previewDraft)) {
			final Route route = routes.get(0);
			final var resolved = KrPsdServiceResolver.resolve(route, platform.id, ClientData.DATA_CACHE);
			ImGui.text(tr("gui.hibarirail.psd_preview_original"));
			ImGui.textWrapped(route.name + " · #" + route.id);
			if (resolved != null) ImGui.textWrapped(resolved.nextStop().name() + " → "
					+ resolved.terminalStop().name());
		} else {
			final var texture = KrPsdMultiServiceTextureCache.get(style,
					KrYmtrPsdDisplayAdapter.fromRoutes(platform.id, routes, previewDraft),
					previewFaceWidth, previewFaceHeight);
			final int sourceX = previewPage * 512;
			final int sliceWidth = Math.min(512, previewFaceWidth - sourceX);
			final float availableWidth = Math.max(1, ImGui.getContentRegionAvailX());
			final float availableHeight = Math.max(1, ImGui.getContentRegionAvailY() - 105);
			final float scale = Math.min(availableWidth / sliceWidth, availableHeight / previewFaceHeight);
			final long textureId = minecraft.getTextureManager().getTexture(texture).getId();
			ImGui.image(textureId, sliceWidth * scale, previewFaceHeight * scale,
					(float) sourceX / previewFaceWidth, 0, (float) (sourceX + sliceWidth) / previewFaceWidth, 1);
			final int capacity = KrPsdMultiServiceTextureCache.capacity(previewFaceHeight);
			if (routes.size() > capacity) {
				final String overflow = routes.subList(capacity, routes.size()).stream()
						.map(route -> Long.toString(route.id)).reduce((a, b) -> a + ", " + b).orElse("");
				ImGui.textWrapped("Overflow Route ID: " + overflow);
			}
		}
		final String missing = previewDraft.routeIds().stream().filter(id -> {
			final Route route = ClientData.DATA_CACHE.routeIdMap.get(id);
			return route == null || KrPsdServiceResolver.boardingIndex(route, platform.id, ClientData.DATA_CACHE) < 0;
		}).map(String::valueOf).reduce((a, b) -> a + ", " + b).orElse("");
		if (!missing.isEmpty()) ImGui.textWrapped("Invalid Route ID: " + missing);
		final int pages = Math.max(1, (previewFaceWidth + 511) / 512);
		ImGui.separator();
		ImGui.beginDisabled(previewPage == 0);
		if (ImGui.button("←")) previewPage--;
		ImGui.endDisabled();
		ImGui.sameLine();
		ImGui.text((previewPage + 1) + " / " + pages);
		ImGui.sameLine();
		ImGui.beginDisabled(previewPage >= pages - 1);
		if (ImGui.button("→")) previewPage++;
		ImGui.endDisabled();
		ImGui.sameLine();
		if (ImGui.button(tr("gui.cancel"))) previewDraft = null;
	}

	private int faceHeight() {
		return style == KrPsdDisplayStyle.TOKYU && minecraft.level != null
				&& minecraft.level.getBlockState(topPos.below()).getBlock() instanceof KrTokyuPsdGlassBlock
				? KrTokyuPsdTextureCache.HEIGHT : KrPsdMultiServiceTextureCache.canvasHeight(style);
	}

	private int faceWidth() {
		return Math.min(4096, switch (style) {
			case MAIN_PSD, MAIN_APG -> 512;
			case LANZHOU -> facePanels(KrLanzhouPsdGlassBlock.class, 32) * 384;
			case TOKYU -> tokyuPanels() * 384;
		});
	}

	private int facePanels(Class<?> glassClass, int maxPanels) {
		if (minecraft.level == null || !glassClass.isInstance(minecraft.level.getBlockState(topPos.below()).getBlock()))
			return 2;
		final Direction side = front.getClockWise();
		int count = 1;
		for (Direction direction : new Direction[]{side, side.getOpposite()}) {
			for (int i = 1; i < maxPanels; i++) {
				final BlockPos candidate = topPos.relative(direction, i);
				if (!glassClass.isInstance(minecraft.level.getBlockState(candidate.below()).getBlock())
						|| !minecraft.level.getBlockState(candidate).hasProperty(BlockPSDTop.FACING)
						|| minecraft.level.getBlockState(candidate).getValue(BlockPSDTop.FACING).getOpposite() != front) break;
				count++;
			}
		}
		return Math.min(count, maxPanels);
	}

	private int tokyuPanels() {
		if (minecraft.level == null || !(minecraft.level.getBlockState(topPos.below()).getBlock()
				instanceof KrTokyuPsdGlassBlock)) return 2;
		final Direction side = front.getClockWise();
		final int left = glassLength(side);
		return Math.min(8, left + glassLength(side.getOpposite()) + 1 - left / 8 * 8);
	}

	private int glassLength(Direction direction) {
		int count = 0;
		for (int i = 1; i <= 128; i++) {
			final BlockPos candidate = topPos.relative(direction, i);
			if (!(minecraft.level.getBlockState(candidate.below()).getBlock() instanceof KrTokyuPsdGlassBlock)
					|| !minecraft.level.getBlockState(candidate).hasProperty(BlockPSDTop.FACING)
					|| minecraft.level.getBlockState(candidate).getValue(BlockPSDTop.FACING).getOpposite() != front) break;
			count++;
		}
		return count;
	}

	private void drawMeta() {
		final long id = editingMeta;
		ImGui.text(tr("gui.hibarirail.psd_service_meta") + "  |  Route ID: " + id);
		ImGui.separator();
		metaDraft.field("gui.hibarirail.psd_type_id", metaDraft.typeId);
		metaDraft.field("gui.hibarirail.psd_type_zh", metaDraft.typeZh);
		metaDraft.field("gui.hibarirail.psd_type_en", metaDraft.typeEn);
		metaDraft.field("gui.hibarirail.psd_marker", metaDraft.marker);
		ImGui.separator();
		metaDraft.field("gui.hibarirail.psd_line_id", metaDraft.lineId);
		metaDraft.field("gui.hibarirail.psd_line_zh", metaDraft.lineZh);
		metaDraft.field("gui.hibarirail.psd_line_en", metaDraft.lineEn);
		metaDraft.field("gui.hibarirail.psd_branch_id", metaDraft.branchId);
		metaDraft.field("gui.hibarirail.psd_branch_zh", metaDraft.branchZh);
		metaDraft.field("gui.hibarirail.psd_branch_en", metaDraft.branchEn);
		ImGui.separator();
		if (ImGui.button(tr("gui.hibarirail.psd_enabled") + ": " + metaDraft.enabled))
			metaDraft.enabled = !metaDraft.enabled;
		ImGui.sameLine();
		if (ImGui.button(tr("gui.hibarirail.psd_show_stops") + ": " + metaDraft.showStops))
			metaDraft.showStops = !metaDraft.showStops;
		ImGui.sameLine();
		if (ImGui.button(tr("gui.hibarirail.psd_show_destination") + ": " + metaDraft.showDestination))
			metaDraft.showDestination = !metaDraft.showDestination;
		ImGui.textWrapped(tr("gui.hibarirail.psd_meta_note"));
		if (!notice.isBlank()) ImGui.textWrapped(notice);
		ImGui.beginDisabled(!ClientData.hasPermission());
		if (ImGui.button(tr("gui.hibarirail.console_save"))) {
			final var changed = metaDraft.snapshot();
			if (!changed.valid()) notice = tr("gui.hibarirail.psd_invalid_id");
			else {
				applyMeta(id, changed);
				editingMeta = null;
				notice = "";
			}
		}
		ImGui.endDisabled();
		ImGui.sameLine();
		if (ImGui.button(tr("gui.cancel"))) { editingMeta = null; notice = ""; }
	}

	private void applyMeta(long routeId, KrPsdDisplayData.ServiceMeta changed) {
		metadata.put(routeId, changed);
		metadata.replaceAll((id, old) -> {
			if (id == routeId) return changed;
			final boolean type = !changed.typeId().isEmpty() && changed.typeId().equals(old.typeId());
			final boolean line = !changed.lineGroupId().isEmpty() && changed.lineGroupId().equals(old.lineGroupId());
			final boolean branch = !changed.branchId().isEmpty() && changed.branchId().equals(old.branchId());
			if (!type && !line && !branch) return old;
			return new KrPsdDisplayData.ServiceMeta(
					type ? changed.typeZh() : old.typeZh(), type ? changed.typeEn() : old.typeEn(),
					type ? changed.marker() : old.marker(),
					line ? changed.lineGroupZh() : old.lineGroupZh(),
					line ? changed.lineGroupEn() : old.lineGroupEn(),
					branch ? changed.branchZh() : old.branchZh(),
					branch ? changed.branchEn() : old.branchEn(),
					old.enabled(), old.showStops(), old.showDestination(),
					old.typeId(), old.lineGroupId(), old.branchId());
		});
	}

	@Override
	public void onClose() {
		if (previewDraft != null) { previewDraft = null; return; }
		if (editingMeta != null) { editingMeta = null; return; }
		if (dirty() || saving) {
			notice = tr("gui.hibarirail.psd_discard_first");
			return;
		}
		minecraft.setScreen(null);
	}

	private static String tr(String key, Object... args) {
		return Component.translatable(key, args).getString();
	}

	private static final class MetaDraft {
		final ImString typeZh, typeEn, marker, lineZh, lineEn, branchZh, branchEn;
		final ImString typeId, lineId, branchId;
		boolean enabled, showStops, showDestination;

		MetaDraft(KrPsdDisplayData.ServiceMeta meta) {
			typeZh = value(meta.typeZh()); typeEn = value(meta.typeEn()); marker = value(meta.marker());
			lineZh = value(meta.lineGroupZh()); lineEn = value(meta.lineGroupEn());
			branchZh = value(meta.branchZh()); branchEn = value(meta.branchEn());
			typeId = value(meta.typeId()); lineId = value(meta.lineGroupId()); branchId = value(meta.branchId());
			enabled = meta.enabled(); showStops = meta.showStops(); showDestination = meta.showDestination();
		}

		private static ImString value(String text) {
			// ImString capacity is UTF-8 bytes; a valid 64-character CJK label needs more than 64 bytes.
			final ImString result = new ImString(256);
			result.set(text);
			return result;
		}

		void field(String key, ImString field) { ImGui.inputText(tr(key), field); }

		KrPsdDisplayData.ServiceMeta snapshot() {
			return new KrPsdDisplayData.ServiceMeta(trim(typeZh), trim(typeEn), trim(marker),
					trim(lineZh), trim(lineEn), trim(branchZh), trim(branchEn),
					enabled, showStops, showDestination, trim(typeId), trim(lineId), trim(branchId));
		}

		private static String trim(ImString field) { return field.get().trim(); }
	}
}
