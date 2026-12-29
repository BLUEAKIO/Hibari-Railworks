package dev.hibari.client.screen;

import dev.hibari.client.network.StationCodeClient;
import dev.hibari.station.BranchEdit;
import dev.hibari.station.BranchTopology;
import dev.hibari.station.ExpressEdit;
import dev.hibari.station.LinePowerSupply;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.mtr.core.data.Route;
import org.mtr.core.data.Station;
import org.mtr.mod.client.MinecraftClientData;

import java.util.Map;

/** Immediate-save power supply, service type and fork settings for one MTR 4 route. */
public final class RouteSettingsScreen extends Screen {
	private enum BranchChoice { AUTO, LOW, HIGH }

	private final Screen parent;
	private final Route route;
	private final BranchTopology.Fork fork;
	private final Map<Long, Station> stationsById;
	private CycleButton<LinePowerSupply> powerSupply;
	private CycleButton<Boolean> express;
	private CycleButton<BranchChoice> branch;
	private int powerRevision, expressRevision, branchRevision;
	private int powerReceipt, expressReceipt, branchReceipt;
	private long powerAt, expressAt, branchAt;
	private boolean waitingPower, waitingExpress, waitingBranch;
	private int span;

	public RouteSettingsScreen(Screen parent, Route route) {
		super(Component.translatable("gui.hibarirail.route_settings"));
		this.parent = parent;
		this.route = route;
		this.stationsById = TransitStationData.stationsById();
		this.fork = BranchTopology.find(route, TransitStationData.routes(),
				TransitStationData.platformStations(), false, StationCodeClient.codes()::isExpress);
	}

	private static boolean canEdit() {
		return StationCodeClient.isReady() && MinecraftClientData.hasPermission();
	}

	@Override
	protected void init() {
		clearWidgets();
		span = Math.min(300, Math.max(120, width - 20));
		final int left = (width - span) / 2;
		int top = Math.max(44, height / 2 - 70);
		powerSupply = CycleButton.<LinePowerSupply>builder(supply -> Component.translatable(supply.translationKey()))
				.withValues(LinePowerSupply.values())
				.withInitialValue(StationCodeClient.powerSupply(route.getId()))
				.create(left, top, span, 20, Component.translatable("gui.hibarirail.power_supply"),
						(widget, supply) -> {
							waitingPower = true;
							powerReceipt = StationCodeClient.codes().receipt();
							powerAt = System.nanoTime();
							widget.active = false;
							StationCodeClient.updatePowerSupply(route.getId(), supply);
						});
		powerSupply.setTooltip(Tooltip.create(Component.translatable("gui.hibarirail.power_supply_hint")));
		powerRevision = StationCodeClient.codes().powerRevision();
		addRenderableWidget(powerSupply);
		top += 28;
		express = CycleButton.<Boolean>builder(value -> Component.translatable(value
						? "gui.hibarirail.service_express" : "gui.hibarirail.service_local"))
				.withValues(false, true).withInitialValue(StationCodeClient.codes().isExpress(route.getId()))
				.withTooltip(value -> Tooltip.create(Component.translatable("gui.hibarirail.service_hint")))
				.create(left, top, span, 20, Component.translatable("gui.hibarirail.service_type"),
						(widget, value) -> {
							waitingExpress = true;
							expressReceipt = StationCodeClient.codes().receipt();
							expressAt = System.nanoTime();
							widget.active = false;
							StationCodeClient.updateExpress(new ExpressEdit(route.getId(), value));
						});
		expressRevision = StationCodeClient.codes().expressRevision();
		addRenderableWidget(express);
		top += 28;
		if (fork != null && fork.editable()) {
			branch = CycleButton.<BranchChoice>builder(this::branchLabel)
					.withValues(BranchChoice.values()).withInitialValue(selectedBranch()).displayOnlyValue()
					.withTooltip(choice -> Tooltip.create(branchHint(choice)))
					.create(left, top, span, 20,
							Component.translatable("gui.hibarirail.branch_main", stationName(fork.key().junction())),
							(widget, choice) -> {
								waitingBranch = true;
								branchReceipt = StationCodeClient.codes().receipt();
								branchAt = System.nanoTime();
								widget.active = false;
								StationCodeClient.updateBranch(new BranchEdit(route.getId(), fork.key(), preference(choice)));
							});
			branchRevision = StationCodeClient.codes().branchRevision();
			addRenderableWidget(branch);
		}
		addRenderableWidget(Button.builder(Component.translatable("gui.done"), button -> onClose())
				.bounds(width / 2 - 75, height - 28, 150, 20).build());
	}

	private Long preference(BranchChoice choice) {
		if (choice == BranchChoice.AUTO) return null;
		return choice == BranchChoice.LOW ? fork.key().low() : fork.key().high();
	}

	private BranchChoice selectedBranch() {
		final Long main = StationCodeClient.codes().mainArm(fork.key());
		if (main == null) return BranchChoice.AUTO;
		return main == fork.key().low() ? BranchChoice.LOW : BranchChoice.HIGH;
	}

	private String stationName(long id) {
		final Station station = stationsById.get(id);
		if (station == null) return "?";
		for (final String part : station.getName().split("\\|")) if (!part.isBlank()) return part;
		return "?";
	}

	private Component direction(BranchChoice choice, boolean compact) {
		final BranchTopology.Arm arm = fork.main(preference(choice));
		final String end = stationName(arm.terminal());
		if (choice == BranchChoice.AUTO) return Component.translatable("gui.hibarirail.branch_auto", end);
		if (compact || arm.terminal() == arm.neighbor()) return Component.literal(end);
		return Component.translatable("gui.hibarirail.branch_via", end, stationName(arm.neighbor()));
	}

	private Component fullLabel(BranchChoice choice) {
		return Component.translatable("gui.hibarirail.branch_main", stationName(fork.key().junction()))
				.append(": ").append(direction(choice, false));
	}

	private Component branchLabel(BranchChoice choice) {
		final var font = Minecraft.getInstance().font;
		final Component full = fullLabel(choice);
		if (font.width(full) <= span - 8) return full;
		final Component compact = direction(choice, true);
		if (font.width(compact) <= span - 8) return compact;
		return Component.literal(font.plainSubstrByWidth(compact.getString(), Math.max(12, span - 18)) + "…");
	}

	private Component branchHint(BranchChoice choice) {
		return Component.translatable("gui.hibarirail.branch_hint", fullLabel(choice));
	}

	private void refresh() {
		final var codes = StationCodeClient.codes();
		if (powerRevision != codes.powerRevision() || waitingPower && powerReceipt != codes.receipt()) {
			powerSupply.setValue(StationCodeClient.powerSupply(route.getId()));
			powerRevision = codes.powerRevision();
			waitingPower = false;
		}
		if (waitingPower && System.nanoTime() - powerAt >= 3_000_000_000L) {
			waitingPower = false;
			powerSupply.setValue(StationCodeClient.powerSupply(route.getId()));
			StationCodeClient.request();
		}
		powerSupply.active = !waitingPower && StationCodeClient.canEditPowerSupply() && canEdit();

		if (expressRevision != codes.expressRevision() || waitingExpress && expressReceipt != codes.receipt()
				|| waitingExpress && System.nanoTime() - expressAt >= 3_000_000_000L) {
			if (waitingExpress && System.nanoTime() - expressAt >= 3_000_000_000L) StationCodeClient.request();
			express.setValue(codes.isExpress(route.getId()));
			expressRevision = codes.expressRevision();
			waitingExpress = false;
		}
		if (!waitingExpress && express.getValue() != codes.isExpress(route.getId())) {
			express.setValue(codes.isExpress(route.getId()));
		}
		express.active = !waitingExpress && StationCodeClient.canEditExpress() && canEdit();

		if (branch != null) {
			final boolean timeout = waitingBranch && System.nanoTime() - branchAt >= 3_000_000_000L;
			if (branchRevision != codes.branchRevision() || waitingBranch && branchReceipt != codes.receipt() || timeout) {
				branch.setValue(selectedBranch());
				branchRevision = codes.branchRevision();
				waitingBranch = false;
				if (timeout) StationCodeClient.request();
			}
			branch.active = !waitingBranch && !codes.isExpress(route.getId())
					&& StationCodeClient.canEditBranch() && canEdit();
		}
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		refresh();
		//? if >=1.20.4 {
		/*
		renderBackground(graphics, mouseX, mouseY, delta);
		*/
		//? } else {
		renderBackground(graphics);
		//? }
		graphics.drawCenteredString(font, title, width / 2, 20, 0xFFFFFF);
		super.render(graphics, mouseX, mouseY, delta);
	}

	@Override
	public void onClose() {
		Minecraft.getInstance().setScreen(parent);
	}

	@Override public boolean isPauseScreen() { return false; }
}
