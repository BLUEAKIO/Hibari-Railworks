package com.kivotosrailway.client;

import com.kivotosrailway.KrPsdDisplayData;
import com.kivotosrailway.KrPsdDisplayNetworking;
import com.kivotosrailway.KrPsdServiceResolver;
import com.kivotosrailway.KrPsdDisplayStyle;
import com.kivotosrailway.KrPsdDoorGroup;
import com.kivotosrailway.KrLanzhouPsdGlassBlock;
import com.kivotosrailway.KrTokyuPsdGlassBlock;
import mtr.block.BlockPSDTop;
import mtr.client.ClientData;
import mtr.data.Platform;
import mtr.data.Route;
import mtr.data.Station;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/** KR platform-door editor: AUTO or an ordered list of selected boarding routes. */
public final class KrConsolePsdConfigScreen extends Screen {
	private static final int ROW_START = 177;
	private static final int ROW_HEIGHT = 34;
	private final Screen parent;
	private final KrPsdDisplayStyle style;
	private final ResourceKey<Level> openedDimension;
	private final Station station;
	private final Platform platform;
	private final Direction front;
	private final BlockPos topPos;
	private final KrPsdDisplayData.Scope scope;
	private KrPsdDoorGroup.Range groupRange;
	private boolean groupMode;
	private final List<Button> routeButtons = new ArrayList<>();
	private final List<Button> upButtons = new ArrayList<>();
	private final List<Button> downButtons = new ArrayList<>();
	private final List<Button> metaButtons = new ArrayList<>();
	private int scroll;
	private String query = "";
	private boolean showSelected;
	private boolean initializedDraft;
	private boolean baseManual;
	private List<Long> baseRouteIds = List.of();
	private Map<Long, KrPsdDisplayData.ServiceMeta> baseMetadata = Map.of();
	private long baseRevision;
	private boolean manual;
	private final List<Long> selectedRouteIds = new ArrayList<>();
	private final Map<Long, KrPsdDisplayData.ServiceMeta> metadata = new HashMap<>();
	private int cacheRevision;
	private long invalidRouteCount;
	private Long repairingRouteId;
	private boolean saving;
	private String notice = "";
	private Button modeButton;
	private Button groupButton;
	private Button inheritButton;
	private Button listButton;
	private Button previewButton;
	private Button clearButton;
	private Button saveButton;
	private Button discardButton;
	private Button backButton;
	private EditBox searchBox;

	public KrConsolePsdConfigScreen(Screen parent, KrPsdDisplayStyle style, Station station, Platform platform, Direction front, BlockPos topPos) {
		super(Component.translatable("gui.hibarirail.psd_config"));
		this.parent = parent;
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
		final int panelWidth = Math.min(480, width - 32);
		final int left = (width - panelWidth) / 2;
		groupRange = KrPsdDisplayClient.groupRange(scope, topPos);
		modeButton = addRenderableWidget(Button.builder(Component.empty(), ignored -> {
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
		}).bounds(left, 99, panelWidth / 2 - 2, 20).build());
		groupButton = addRenderableWidget(Button.builder(Component.empty(), ignored -> {
			if (dirty()) {
				notice = Component.translatable("gui.hibarirail.psd_discard_first").getString();
				return;
			}
			groupMode = !groupMode;
			loadDraft();
		}).bounds(left + panelWidth / 2 + 2, 99, panelWidth / 2 - 2, 20).build());
		clearButton = addRenderableWidget(Button.builder(Component.translatable("gui.hibarirail.psd_clear_selection"),
				ignored -> { selectedRouteIds.clear(); metadata.clear(); notice = ""; })
				.bounds(left + panelWidth - 184, 126, 90, 20).build());
		listButton = addRenderableWidget(Button.builder(Component.empty(), ignored -> {
			repairingRouteId = null;
			showSelected = !showSelected;
			scroll = 0;
		}).bounds(left, 126, Math.min(142, (panelWidth - 188) / 2), 20).build());
		previewButton = addRenderableWidget(Button.builder(Component.translatable("gui.hibarirail.psd_preview_title"),
				ignored -> openPreview()).bounds(left + Math.min(142, (panelWidth - 188) / 2) + 4, 126,
				Math.min(142, (panelWidth - 188) / 2), 20).build());
		inheritButton = addRenderableWidget(Button.builder(Component.translatable("gui.hibarirail.psd_inherit"),
				ignored -> {
					if (groupMode) { manual = false; selectedRouteIds.clear(); metadata.clear(); }
					else save(true);
				})
				.bounds(left + panelWidth - 90, 126, 90, 20).build());
		searchBox = new EditBox(font, left, 151, panelWidth, 18,
				Component.translatable("gui.hibarirail.psd_search_routes"));
		searchBox.setMaxLength(80);
		searchBox.setHint(Component.translatable("gui.hibarirail.psd_search_routes"));
		searchBox.setValue(query);
		searchBox.setResponder(value -> { query = value; scroll = 0; });
		addRenderableWidget(searchBox);
		routeButtons.clear();
		upButtons.clear();
		downButtons.clear();
		metaButtons.clear();
		for (int slot = 0; slot < visibleRows(); slot++) {
			final int row = slot;
			final int y = ROW_START + slot * ROW_HEIGHT;
			routeButtons.add(addRenderableWidget(Button.builder(Component.empty(), ignored -> chooseRow(row))
					.bounds(left, y, panelWidth - 68, 32).build()));
			upButtons.add(addRenderableWidget(Button.builder(Component.literal("↑"), ignored -> moveRow(row, -1))
					.bounds(left + panelWidth - 66, y, 21, 32).build()));
			downButtons.add(addRenderableWidget(Button.builder(Component.literal("↓"), ignored -> moveRow(row, 1))
					.bounds(left + panelWidth - 44, y, 21, 32).build()));
			metaButtons.add(addRenderableWidget(Button.builder(Component.literal("…"), ignored -> openMeta(row))
						.bounds(left + panelWidth - 22, y, 21, 32).build()));
		}
		final int footerWidth = Math.min(340, width - 32);
		final int footerLeft = (width - footerWidth) / 2;
		final int footerButtonWidth = (footerWidth - 12) / 3;
		saveButton = addRenderableWidget(Button.builder(Component.translatable("gui.hibarirail.console_save"),
				ignored -> save()).bounds(footerLeft, height - 28, footerButtonWidth, 20).build());
		discardButton = addRenderableWidget(Button.builder(Component.translatable("gui.hibarirail.psd_discard"),
				ignored -> loadDraft()).bounds(footerLeft + footerButtonWidth + 6, height - 28, footerButtonWidth, 20).build());
		backButton = addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), ignored -> onClose())
				.bounds(footerLeft + 2 * (footerButtonWidth + 6), height - 28, footerButtonWidth, 20).build());
		if (!initializedDraft && KrPsdDisplayClient.isReady()) loadDraft();
		refreshButtons();
	}

	private List<Route> candidates() {
		return ClientData.ROUTES.stream()
				.filter(route -> KrPsdServiceResolver.boardingIndex(route, platform.id, ClientData.DATA_CACHE) >= 0)
				.sorted(Comparator.comparing(this::directionFromHere).thenComparingLong(route -> route.id)).toList();
	}

	private String directionFromHere(Route route) {
		final KrPsdServiceResolver.ResolvedService resolved = KrPsdServiceResolver.resolve(route,
				platform.id, ClientData.DATA_CACHE);
		return resolved == null ? "#" + route.id
				: station.name.split("\\|", 2)[0] + " → " + resolved.terminalStop().name().split("\\|", 2)[0];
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
		repairingRouteId = null;
		metadata.clear();
		metadata.putAll(config.metadata());
		initializedDraft = true;
		cacheRevision = KrPsdDisplayClient.revision();
		saving = false;
		notice = "";
	}

	private boolean dirty() {
		return manual != baseManual || !Objects.equals(manual ? selectedRouteIds : List.of(),
				baseManual ? baseRouteIds : List.of()) || !Objects.equals(metadata, baseMetadata);
	}

	private int visibleRows() {
		return Math.max(1, (height - ROW_START - 111) / ROW_HEIGHT);
	}

	private List<Long> rows() {
		return rows(showSelected ? List.of() : candidates());
	}

	private List<Long> rows(List<Route> candidates) {
		final String filter = query.trim().toLowerCase(Locale.ROOT);
		if (showSelected) return selectedRouteIds.stream().filter(id -> matches(id, filter)).toList();
		return candidates.stream().map(route -> route.id).filter(id -> matches(id, filter)).toList();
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
		final Station nextStation = next < 0 ? null : ClientData.DATA_CACHE.platformIdToStation.get(route.platformIds.get(next).platformId);
		return nextStation != null && nextStation.name.toLowerCase(Locale.ROOT).contains(filter);
	}

	private void refreshButtons() {
		final boolean ready = initializedDraft && KrPsdDisplayClient.isReady();
		final boolean editable = ready && ClientData.hasPermission() && !saving;
		modeButton.active = editable;
		modeButton.setMessage(Component.translatable(manual ? "gui.hibarirail.psd_manual"
				: groupMode ? "gui.hibarirail.psd_inherit" : "gui.hibarirail.psd_auto"));
		groupButton.active = ready && groupRange != null && groupRange.length() > 1 && !saving && !dirty();
		groupButton.setMessage(Component.translatable(groupMode
				? "gui.hibarirail.psd_edit_platform" : "gui.hibarirail.psd_edit_group"));
		inheritButton.setMessage(Component.translatable(groupMode
				? "gui.hibarirail.psd_inherit" : "gui.hibarirail.psd_batch_apply",
				KrPsdDisplayClient.activeGroupCount(scope)));
		listButton.active = ready;
		previewButton.active = ready;
		listButton.setMessage(Component.translatable(showSelected ? "gui.hibarirail.psd_show_candidates"
				: "gui.hibarirail.psd_show_selected", selectedRouteIds.size()));
		clearButton.active = editable && manual && !selectedRouteIds.isEmpty();
		discardButton.active = ready && !saving && dirty();
		backButton.active = !saving;
		final List<Route> options = candidates();
		final Set<Long> candidateIds = options.stream().map(route -> route.id).collect(Collectors.toSet());
		invalidRouteCount = selectedRouteIds.stream().filter(id -> !candidateIds.contains(id)).count();
		final List<Long> enabledIds = selectedRouteIds.stream()
				.filter(id -> metadata.getOrDefault(id, KrPsdDisplayData.ServiceMeta.DEFAULT).enabled()).toList();
		final int shown = KrPsdMultiServiceTextureCache.visibleCount(
				faceHeight(), enabledIds.size());
		final boolean definitionsValid = KrPsdDisplayData.definitionsConsistent(selectedRouteIds, metadata);
		final List<Long> collision = manual ? KrPsdServiceResolver.displayCollision(selectedRouteIds.stream()
				.map(ClientData.DATA_CACHE.routeIdMap::get).filter(Objects::nonNull).toList(),
				platform.id, ClientData.DATA_CACHE, metadata, KrStationCodeClient::routeServiceName) : List.of();
		final boolean validDraft = !manual || invalidRouteCount == 0
				&& enabledIds.size() <= shown && definitionsValid && collision.isEmpty();
		saveButton.active = editable && dirty() && validDraft;
		inheritButton.active = editable && (groupMode ? manual
				: validDraft && KrPsdDisplayClient.activeGroupCount(scope) > 0);
		final List<Long> rows = rows(options);
		scroll = Math.max(0, Math.min(scroll, Math.max(0, rows.size() - routeButtons.size())));
		for (int slot = 0; slot < routeButtons.size(); slot++) {
			final Button button = routeButtons.get(slot);
			final Button up = upButtons.get(slot);
			final Button down = downButtons.get(slot);
			final Button meta = metaButtons.get(slot);
			final int index = scroll + slot;
			button.visible = index < rows.size();
			up.visible = down.visible = button.visible && showSelected && manual;
			meta.visible = button.visible && showSelected && manual;
			if (!button.visible) continue;
			button.active = editable && manual;
			final long id = rows.get(index);
			final Route route = ClientData.DATA_CACHE.routeIdMap.get(id);
			final String name = KrStationCodeClient.routeServiceName(id);
			final int selectedOrder = selectedRouteIds.indexOf(id);
			final int visibleOrder = enabledIds.indexOf(id);
			final String label = (selectedOrder >= 0 ? "[" + (visibleOrder >= shown ? "!" : "✓")
					+ (selectedOrder + 1) + "] " : "[ ] ")
					+ (route == null ? Component.translatable("gui.hibarirail.psd_invalid_service").getString()
					: directionFromHere(route) + "  ·  "
					+ (name.isBlank() ? route.name.split("\\|", 2)[0] : name)) + "  #" + id;
			button.setMessage(Component.literal(font.plainSubstrByWidth(label, button.getWidth() - 12)));
			up.active = editable && selectedOrder > 0;
			down.active = editable && selectedOrder >= 0 && selectedOrder < selectedRouteIds.size() - 1;
			meta.active = editable && selectedOrder >= 0;
			meta.setMessage(Component.literal(route == null || !candidateIds.contains(id) ? "↻" : "…"));
		}
	}

	private void chooseRow(int slot) {
		final List<Long> options = rows();
		final int index = scroll + slot;
		if (index >= options.size()) return;
		final long id = options.get(index);
		if (repairingRouteId != null) {
			final int oldIndex = selectedRouteIds.indexOf(repairingRouteId);
			if (selectedRouteIds.contains(id)) {
				notice = Component.translatable("gui.hibarirail.psd_replacement_duplicate").getString();
				return;
			}
			if (oldIndex >= 0) {
				selectedRouteIds.set(oldIndex, id);
				final KrPsdDisplayData.ServiceMeta previous = metadata.remove(repairingRouteId);
				if (previous != null) metadata.put(id, previous);
			}
			repairingRouteId = null;
			showSelected = true;
			notice = "";
			return;
		}
		if (selectedRouteIds.remove(id)) metadata.remove(id);
		else selectedRouteIds.add(id);
		notice = "";
	}

	private void openMeta(int slot) {
		final List<Long> visible = rows();
		final int row = scroll + slot;
		if (row >= visible.size()) return;
		final long id = visible.get(row);
		final Route route = ClientData.DATA_CACHE.routeIdMap.get(id);
		if (route == null || KrPsdServiceResolver.boardingIndex(route, platform.id, ClientData.DATA_CACHE) < 0) {
			repairingRouteId = id;
			showSelected = false;
			searchBox.setValue("");
			scroll = 0;
			notice = Component.translatable("gui.hibarirail.psd_choose_replacement", id).getString();
			return;
		}
		final var current = metadata.getOrDefault(id, KrPsdDisplayData.ServiceMeta.DEFAULT);
		minecraft.setScreen(new KrPsdServiceMetaScreen(this, id, current, meta -> applyMeta(id, meta)));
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

	private void openPreview() {
		if (!initializedDraft) return;
		final KrPsdDisplayData.Config draft = groupMode && !manual ? KrPsdDisplayClient.get(scope)
				: new KrPsdDisplayData.Config(manual, selectedRouteIds, baseRevision, metadata);
		minecraft.setScreen(new KrPsdPreviewScreen(this, style, platform.id, draft,
				faceWidth(), faceHeight()));
	}

	private int faceHeight() {
		return style == KrPsdDisplayStyle.TOKYU && minecraft.level != null
				&& minecraft.level.getBlockState(topPos.below()).getBlock() instanceof KrTokyuPsdGlassBlock
				? KrTokyuPsdTextureCache.HEIGHT : KrPsdMultiServiceTextureCache.canvasHeight(style);
	}

	private int faceWidth() {
		final int width = switch (style) {
			case MAIN_PSD, MAIN_APG -> 512;
			case LANZHOU -> facePanels(KrLanzhouPsdGlassBlock.class, 32) * 384;
			case TOKYU -> tokyuPanels() * 384;
		};
		return Math.min(4096, width);
	}

	private int facePanels(Class<?> glassClass, int maxPanels) {
		if (minecraft.level == null || !glassClass.isInstance(minecraft.level.getBlockState(topPos.below()).getBlock()))
			return 2;
		final Direction side = front.getClockWise();
		int count = 1;
		for (final Direction direction : new Direction[]{side, side.getOpposite()}) {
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
		final int right = glassLength(side.getOpposite());
		return Math.min(8, left + right + 1 - left / 8 * 8);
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

	private void moveRow(int slot, int offset) {
		final List<Long> visible = rows();
		final int row = scroll + slot;
		if (row >= visible.size()) return;
		final int index = selectedRouteIds.indexOf(visible.get(row));
		final int target = index + offset;
		if (index < 0 || target < 0 || target >= selectedRouteIds.size()) return;
		java.util.Collections.swap(selectedRouteIds, index, target);
		notice = "";
	}

	private void save() {
		save(false);
	}

	private void save(boolean batch) {
		if (batch ? !inheritButton.active : !saveButton.active) return;
		saving = true;
		notice = Component.translatable("gui.hibarirail.psd_saving").getString();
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
					notice = Component.translatable("gui.hibarirail.psd_saved").getString();
				} else {
					notice = Component.translatable(status == KrPsdDisplayClient.TIMEOUT
							? "gui.hibarirail.psd_save_timeout" : status == KrPsdDisplayNetworking.CONFLICT
							? "gui.hibarirail.psd_conflict" : status == KrPsdDisplayNetworking.NO_PERMISSION
							? "gui.hibarirail.console_read_only" : status == KrPsdDisplayNetworking.DISCONNECTED
							? "gui.hibarirail.psd_not_ready" : status == KrPsdDisplayNetworking.AMBIGUOUS
							? "gui.hibarirail.psd_ambiguous" : status == KrPsdDisplayNetworking.STORAGE_ERROR
							? "gui.hibarirail.storage_error" : "gui.hibarirail.psd_invalid").getString();
				}
			})) {
			saving = false;
			notice = Component.translatable("gui.hibarirail.psd_not_ready").getString();
		}
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
		if (mouseY >= ROW_START && mouseY < height - 90) {
			scroll -= (int) Math.signum(amount);
			refreshButtons();
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, amount);
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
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
					: KrPsdDisplayClient.get(scope)).revision() != baseRevision) {
				notice = Component.translatable("gui.hibarirail.psd_conflict").getString();
			}
		}
		refreshButtons();
		renderBackground(graphics);
		graphics.drawCenteredString(font, Component.translatable("gui.hibarirail.psd_style_" + style.id()),
				width / 2, 12, 0xFFFFFF);
		graphics.drawCenteredString(font, font.plainSubstrByWidth(station.name.split("\\|", 2)[0]
				+ "  #" + station.id, width - 32), width / 2, 30, 0xAAAAAA);
		graphics.drawCenteredString(font, font.plainSubstrByWidth(Component.translatable(
				"gui.hibarirail.psd_target_platform", platform.name, platform.id).getString(), width - 32),
				width / 2, 51, 0xFFFFFF);
		graphics.drawCenteredString(font, Component.translatable("gui.hibarirail.psd_face",
				Component.translatable("gui.hibarirail.psd_face_" + front.getName())),
				width / 2, 76, 0xFFFFFF);
		final List<Long> rows = rows();
		if (rows.isEmpty()) graphics.drawCenteredString(font,
				Component.translatable(showSelected ? "gui.hibarirail.psd_no_selected"
						: query.isBlank() ? "gui.hibarirail.psd_no_services" : "gui.hibarirail.psd_no_matches"),
				width / 2, ROW_START + 6, 0xAAAAAA);
		final String preview;
		if (!manual) {
			preview = Component.translatable(groupMode ? "gui.hibarirail.psd_preview_inherit"
					: "gui.hibarirail.psd_preview_auto").getString();
		} else if (selectedRouteIds.isEmpty()) {
			preview = Component.translatable("gui.hibarirail.psd_preview_empty").getString();
		} else {
			final int enabled = (int) selectedRouteIds.stream()
					.filter(id -> metadata.getOrDefault(id, KrPsdDisplayData.ServiceMeta.DEFAULT).enabled()).count();
			final int shown = KrPsdMultiServiceTextureCache.visibleCount(
					faceHeight(), enabled);
			preview = shown < enabled
					? Component.translatable("gui.hibarirail.psd_preview_overflow",
						enabled, shown).getString()
					: Component.translatable("gui.hibarirail.psd_preview_count",
					selectedRouteIds.size()).getString();
		}
		if (height >= 340) graphics.drawCenteredString(font,
				Component.translatable(groupMode ? "gui.hibarirail.psd_group_scope"
						: "gui.hibarirail.psd_platform_scope")
						.append(" · " + (groupRange == null ? 1 : groupRange.length())),
				width / 2, height - 103, 0xAAAAAA);
		if (height >= 320) graphics.drawCenteredString(font,
				Component.translatable("gui.hibarirail.psd_target_position",
						topPos.getX(), topPos.getY(), topPos.getZ()), width / 2, height - 89, 0xAAAAAA);
		if (height >= 280) graphics.drawCenteredString(font, font.plainSubstrByWidth(preview, width - 32),
				width / 2, height - 73, 0xFFFFFF);
		if (dirty()) graphics.drawCenteredString(font, Component.translatable("gui.hibarirail.psd_unsaved"),
				width / 2, height - 58, 0xAAAAAA);
		final String shownNotice = !KrPsdDisplayClient.isReady()
				? Component.translatable("gui.hibarirail.psd_not_ready").getString()
				: !notice.isBlank() ? notice : manual && invalidRouteCount > 0
				? Component.translatable("gui.hibarirail.psd_invalid_selection_count", invalidRouteCount).getString()
				: manual && !KrPsdDisplayData.definitionsConsistent(selectedRouteIds, metadata)
					? Component.translatable("gui.hibarirail.psd_group_conflict").getString()
					: manual && !KrPsdServiceResolver.displayCollision(selectedRouteIds.stream()
						.map(ClientData.DATA_CACHE.routeIdMap::get).filter(Objects::nonNull).toList(),
						platform.id, ClientData.DATA_CACHE, metadata, KrStationCodeClient::routeServiceName).isEmpty()
					? Component.translatable("gui.hibarirail.psd_ambiguous").getString() : "";
		if (!shownNotice.isBlank()) graphics.drawCenteredString(font, font.plainSubstrByWidth(shownNotice, width - 32),
				width / 2, height - 43, 0xFFAAAAAA);
		super.render(graphics, mouseX, mouseY, delta);
		for (int slot = 0; slot < routeButtons.size() && scroll + slot < rows.size(); slot++) {
			final long id = rows.get(scroll + slot);
			final Route route = ClientData.DATA_CACHE.routeIdMap.get(id);
			final int index = route == null ? -1 : KrPsdServiceResolver.boardingIndex(route, platform.id, ClientData.DATA_CACHE);
			final String detail;
			if (index < 0) detail = Component.translatable("gui.hibarirail.psd_invalid_detail").getString();
			else {
				final int next = KrPsdServiceResolver.nextBoardingIndex(route, index, ClientData.DATA_CACHE);
				final Station nextStation = next < 0 ? null : ClientData.DATA_CACHE.platformIdToStation.get(route.platformIds.get(next).platformId);
				detail = Component.translatable("gui.hibarirail.psd_service_detail",
						ClientData.DATA_CACHE.getFormattedRouteDestination(route, index, ""),
						nextStation == null ? "?" : nextStation.name.split("\\|", 2)[0]).getString();
			}
			final Button row = routeButtons.get(slot);
			graphics.drawString(font, font.plainSubstrByWidth(detail, row.getWidth() - 12),
					row.getX() + 6, row.getY() + 21, index < 0 ? 0xFFAAAA : 0xAAAAAA);
		}
	}

	@Override
	public void onClose() {
		if (dirty() || saving) {
			notice = Component.translatable("gui.hibarirail.psd_discard_first").getString();
			return;
		}
		minecraft.setScreen(parent);
	}
}
