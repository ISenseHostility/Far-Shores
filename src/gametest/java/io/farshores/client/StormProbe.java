package io.farshores.client;

import io.farshores.storm.Storm;

/** Lets the tests ask when lightning is showing. */
public final class StormProbe {
	private StormProbe() {
	}

	public static boolean flaring(Storm storm, long time) {
		Flash flash = Flash.of(storm, time + 1);
		return flash.bolt() && flash.brightness(time + 1) > 0.8F;
	}
}
