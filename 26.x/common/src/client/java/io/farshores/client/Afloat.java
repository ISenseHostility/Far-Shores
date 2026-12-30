package io.farshores.client;

/** What the sea adds to the picture of a boat, or of whoever is steering a ship. Every entity's picture has room for it. */
public interface Afloat {
	BoatRock farshores$rock();

	void farshores$rock(BoatRock rock);

	boolean farshores$steers();

	void farshores$steers(boolean steers);
}
