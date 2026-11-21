package com.kivotosrailway;

/** The YMTR-facing boundary for its setOpen(int) train signal. */
final class KrYmtrDoorSignalAdapter {
	private KrYmtrDoorSignalAdapter() {
	}

	static KrDoorOpenCommand translate(int ymtrOpenValue) {
		return new KrDoorOpenCommand(ymtrOpenValue);
	}
}
