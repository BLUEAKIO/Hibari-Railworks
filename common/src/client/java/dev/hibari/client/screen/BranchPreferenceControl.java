package dev.hibari.client.screen;

import dev.hibari.client.network.StationCodeClient;
import dev.hibari.station.BranchEdit;
import dev.hibari.station.BranchTopology;
import mtr.client.ClientData;
import mtr.data.Station;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.CycleButton;
//? if <1.19 {
//? } else {
import net.minecraft.client.gui.components.Tooltip;
//? }
import net.minecraft.network.chat.Component;

/** One immediately saved choice for both directions of a two-arm fork. */
public final class BranchPreferenceControl {
	private enum Choice { AUTO, LOW, HIGH }

	private final BranchTopology.Fork fork;
	private final CycleButton<Choice> button;
	private final int width;
	private int revision, receipt;
	private boolean waiting;
	private long submittedAt;

	public BranchPreferenceControl(BranchTopology.Fork fork, int x, int y, int width) {
		this.fork = fork;
		this.width = width;
		button = CycleButton.<Choice>builder(this::label)
				.withValues(Choice.values()).withInitialValue(selected()).displayOnlyValue()
				//? if <1.19 {
				/*
				.withTooltip(choice -> Minecraft.getInstance().font.split(hint(choice), 180))
				.create(x, y, width, 20, new net.minecraft.network.chat.TranslatableComponent("gui.hibarirail.branch_main", name(fork.key().junction())),
				*/
				//? } else {
				.withTooltip(choice -> Tooltip.create(hint(choice)))
				.create(x, y, width, 20, Component.translatable("gui.hibarirail.branch_main", name(fork.key().junction())),
				//? }
						(widget, choice) -> {
							waiting = true;
							receipt = StationCodeClient.codes().receipt();
							submittedAt = System.nanoTime();
							widget.active = false;
							StationCodeClient.updateBranch(new BranchEdit(fork.current().route().id, fork.key(), preference(choice)));
						});
		revision = StationCodeClient.codes().branchRevision();
		refresh();
	}

	public CycleButton<?> button() { return button; }

	private Long preference(Choice choice) {
		if (choice == Choice.AUTO) return null;
		return choice == Choice.LOW ? fork.key().low() : fork.key().high();
	}

	private Choice selected() {
		Long main = StationCodeClient.codes().mainArm(fork.key());
		if (main == null) return Choice.AUTO;
		return main == fork.key().low() ? Choice.LOW : Choice.HIGH;
	}

	private static String name(long id) {
		Station station = ClientData.DATA_CACHE.stationIdMap.get(id);
		if (station == null) return "?";
		String[] parts = station.name.split("\\|");
		for (String part : parts) if (!part.isBlank()) return part;
		return "?";
	}

	private Component direction(Choice choice, boolean compact) {
		var arm = fork.main(preference(choice));
		String end = name(arm.terminal());
		//? if <1.19 {
		/*
		if (choice == Choice.AUTO) return new net.minecraft.network.chat.TranslatableComponent("gui.hibarirail.branch_auto", end);
		if (compact || arm.terminal() == arm.neighbor()) return new net.minecraft.network.chat.TextComponent(end);
		return new net.minecraft.network.chat.TranslatableComponent("gui.hibarirail.branch_via", end, name(arm.neighbor()));
		*/
		//? } else {
		if (choice == Choice.AUTO) return Component.translatable("gui.hibarirail.branch_auto", end);
		if (compact || arm.terminal() == arm.neighbor()) return Component.literal(end);
		return Component.translatable("gui.hibarirail.branch_via", end, name(arm.neighbor()));
		//? }
	}

	private Component fullLabel(Choice choice) {
		//? if <1.19 {
		/*
		return new net.minecraft.network.chat.TranslatableComponent("gui.hibarirail.branch_main", name(fork.key().junction()))
		*/
		//? } else {
		return Component.translatable("gui.hibarirail.branch_main", name(fork.key().junction()))
		//? }
				.append(": ").append(direction(choice, false));
	}

	private Component label(Choice choice) {
		var font = Minecraft.getInstance().font;
		Component full = fullLabel(choice);
		if (font.width(full) <= width - 8) return full;
		Component compact = direction(choice, true);
		if (font.width(compact) <= width - 8) return compact;
		//? if <1.19 {
		/*
		return new net.minecraft.network.chat.TextComponent(font.plainSubstrByWidth(compact.getString(), width - 18) + "…");
		*/
		//? } else {
		return Component.literal(font.plainSubstrByWidth(compact.getString(), width - 18) + "…");
		//? }
	}

	private Component hint(Choice choice) {
		//? if <1.19 {
		/*
		return new net.minecraft.network.chat.TranslatableComponent("gui.hibarirail.branch_hint", fullLabel(choice));
		*/
		//? } else {
		return Component.translatable("gui.hibarirail.branch_hint", fullLabel(choice));
		//? }
	}

	public void refresh() {
		var codes = StationCodeClient.codes();
		boolean timeout = waiting && System.nanoTime() - submittedAt >= 3_000_000_000L;
		if (revision != codes.branchRevision() || waiting && receipt != codes.receipt() || timeout) {
			button.setValue(selected());
			revision = codes.branchRevision();
			waiting = false;
			if (timeout) StationCodeClient.request();
		}
		button.active = !waiting && StationCodeClient.canEditBranch() && ClientData.hasPermission();
	}
}
