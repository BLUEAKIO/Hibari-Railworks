package dev.hibari.mtr4;

import java.util.Set;
import java.util.LinkedHashSet;

public final class Station {
	public final long id;
	public final String name;
	public final Set<Station> connected = new LinkedHashSet<>();

	public Station(long id, String name) {
		this.id = id;
		this.name = name;
		connected.add(this);
	}
}
