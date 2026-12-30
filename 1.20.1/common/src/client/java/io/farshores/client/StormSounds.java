package io.farshores.client;

import io.farshores.storm.Gales;
import io.farshores.storm.Storm;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/** The wind while you are in it, and thunder a long way off while you are not. */
final class StormSounds {
	private static final double HEARD_FROM = 1000;
	/** Blocks a tick: sound takes its time over open water. */
	private static final double SPEED_OF_SOUND = 17;
	private static Wind wind;

	private StormSounds() {
	}

	static void tick(Minecraft client) {
		ClientLevel level = client.level;
		if (level == null || client.player == null || client.isPaused()) {
			return;
		}

		if (StormSky.strength(1) > 0.02F && (wind == null || wind.isStopped())) {
			wind = new Wind();
			client.getSoundManager().play(wind);
		}

		long time = level.getGameTime();
		for (Storm storm : Gales.known(level)) {
			double distance = storm.distance(time, client.player.getX(), client.player.getZ());
			if (distance > Storm.EDGE && distance < HEARD_FROM && storm.vigor(time) > 0.4 && Flash.of(storm, time).startsAt(time)) {
				float loud = (float) (1 - distance / HEARD_FROM);
				client.getSoundManager().playDelayed(
					new SimpleSoundInstance(
						SoundEvents.LIGHTNING_BOLT_THUNDER.getLocation(), SoundSource.WEATHER, 0.06F + 0.3F * loud * loud, 0.55F + level.getRandom().nextFloat() * 0.15F,
						SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true
					),
					(int) (distance / SPEED_OF_SOUND)
				);
			}
		}
	}

	private static final class Wind extends AbstractTickableSoundInstance {
		private Wind() {
			super(SoundEvents.ELYTRA_FLYING, SoundSource.WEATHER, SoundInstance.createUnseededRandom());
			this.looping = true;
			this.delay = 0;
			this.volume = 0.001F;
			this.pitch = 0.6F;
			this.relative = true;
			this.attenuation = SoundInstance.Attenuation.NONE;
		}

		@Override
		public void tick() {
			ClientLevel level = Minecraft.getInstance().level;
			float strength = StormSky.strength(1);
			if (level == null || strength <= 0) {
				this.stop();
				return;
			}

			// Gusts: two slow waves that never quite line up.
			double time = level.getGameTime() * 0.05;
			float gust = (float) (0.75 + 0.15 * Math.sin(time * 1.7) + 0.1 * Math.sin(time * 0.73 + 1));
			boolean under = Minecraft.getInstance().player != null && Minecraft.getInstance().player.isUnderWater();
			this.volume = 0.55F * strength * gust * (under ? 0.15F : 1);
			this.pitch = 0.5F + 0.16F * strength * gust;
		}
	}
}
