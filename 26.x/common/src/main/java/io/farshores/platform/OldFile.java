package io.farshores.platform;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;

/** In 1.21.1 and 1.20.1 what we save with the world had another name and place, where the game does not look any more. */
public final class OldFile {
	private static final Logger LOGGER = LogUtils.getLogger();

	private OldFile() {
	}

	/**
	 * Hands over what is in the old file, if the world comes with one, and then puts the file aside. If the game stops in
	 * between it is handed over again, so adding it twice may not make a difference.
	 */
	public static <T> void bring(ServerLevel level, String name, Codec<T> codec, Consumer<T> to) {
		Path file = level.getServer().getWorldPath(LevelResource.ROOT).resolve("data").resolve(name + ".dat");
		if (!Files.exists(file)) {
			return;
		}
		try {
			CompoundTag kept = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap()).getCompoundOrEmpty("data").getCompoundOrEmpty("data");
			Optional<T> old = codec.parse(NbtOps.INSTANCE, kept).resultOrPartial(error -> LOGGER.warn("Could not read all of {}: {}", file, error));
			if (old.isPresent()) {
				to.accept(old.get());
				level.getServer().overworld().getDataStorage().saveAndJoin();
				Files.move(file, file.resolveSibling(name + ".dat_old"), StandardCopyOption.REPLACE_EXISTING);
			}
		} catch (IOException e) {
			LOGGER.warn("Could not bring over {}", file, e);
		}
	}
}
