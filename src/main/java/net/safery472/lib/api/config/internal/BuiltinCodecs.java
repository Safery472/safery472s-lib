// Copyright 2026 Safery472
// SPDX-License-Identifier: Apache-2.0

package net.safery472.lib.api.config.internal;

import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.safery472.lib.api.config.ValueDeserializer;
import net.safery472.lib.api.config.ValueSerializer;

import java.lang.reflect.Type;
import java.nio.file.Path;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Built-in codecs for Minecraft and Java types that are common in configs.
 *
 * <p>Every entry is registered through {@link CodecRegistry#register}, so
 * downstream mods can replace an entry rather than being stuck with it. A
 * field-local {@link net.safery472.lib.api.config.ValueCodec} still takes
 * precedence over everything here.</p>
 *
 * <p>The Minecraft codecs target Yarn mappings for 1.21.1. In particular,
 * {@code Identifier} uses {@code tryParse(String)} (the 1.21+ replacement
 * for the old constructor) and {@code BlockPos} uses {@code asLong()} /
 * {@code fromLong(long)}, both of which are present in that mapping set.</p>
 */
public final class BuiltinCodecs {
	private BuiltinCodecs() {}

	/** Registers every built-in codec. Idempotent; later calls replace earlier ones. */
	public static void register() {
		registerIdentifier();
		registerVec3d();
		registerBlockPos();
		registerText();
		registerUuid();
		registerPath();
		registerPattern();
	}

	private static void registerIdentifier() {
		CodecRegistry.register(Identifier.class,
			(ValueSerializer<Identifier>) Identifier::toString,
			new ValueDeserializer<Identifier>() {
				@Override
				public Identifier deserialize(Object raw, Type type) {
					Identifier parsed = Identifier.tryParse(raw.toString());
					if (parsed == null) {
						throw new IllegalArgumentException(
							"Cannot parse '" + raw + "' as an Identifier; expected <namespace>:<path>.");
					}
					return parsed;
				}
			});
	}

	private static void registerVec3d() {
		CodecRegistry.register(Vec3d.class,
			(ValueSerializer<Vec3d>) vec -> vec.x + "," + vec.y + "," + vec.z,
			new ValueDeserializer<Vec3d>() {
				@Override
				public Vec3d deserialize(Object raw, Type type) {
					String[] parts = raw.toString().split(",");
					if (parts.length != 3) {
						throw new IllegalArgumentException(
							"Cannot parse '" + raw + "' as a Vec3d; expected x,y,z.");
					}
					try {
						return new Vec3d(
							Double.parseDouble(parts[0].trim()),
							Double.parseDouble(parts[1].trim()),
							Double.parseDouble(parts[2].trim()));
					}
					catch (NumberFormatException exception) {
						throw new IllegalArgumentException(
							"Cannot parse '" + raw + "' as a Vec3d; expected x,y,z.", exception);
					}
				}
			});
	}

	private static void registerBlockPos() {
		CodecRegistry.register(BlockPos.class,
			(ValueSerializer<BlockPos>) pos -> Long.toString(pos.asLong()),
			new ValueDeserializer<BlockPos>() {
				@Override
				public BlockPos deserialize(Object raw, Type type) {
					try {
						return BlockPos.fromLong(Long.parseLong(raw.toString().trim()));
					}
					catch (NumberFormatException exception) {
						throw new IllegalArgumentException(
							"Cannot parse '" + raw + "' as a BlockPos; expected a packed long.", exception);
					}
				}
			});
	}

	private static void registerText() {
		CodecRegistry.register(Text.class,
			(ValueSerializer<Text>) Text::getString,
			new ValueDeserializer<Text>() {
				@Override
				public Text deserialize(Object raw, Type type) {
					return Text.literal(raw.toString());
				}
			});
	}

	private static void registerUuid() {
		CodecRegistry.register(UUID.class,
			(ValueSerializer<UUID>) UUID::toString,
			new ValueDeserializer<UUID>() {
				@Override
				public UUID deserialize(Object raw, Type type) {
					try {
						return UUID.fromString(raw.toString().trim());
					}
					catch (IllegalArgumentException exception) {
						throw new IllegalArgumentException(
							"Cannot parse '" + raw + "' as a UUID.", exception);
					}
				}
			});
	}

	private static void registerPath() {
		CodecRegistry.register(Path.class,
			(ValueSerializer<Path>) Path::toString,
			new ValueDeserializer<Path>() {
				@Override
				public Path deserialize(Object raw, Type type) {
					return Path.of(raw.toString());
				}
			});
	}

	private static void registerPattern() {
		CodecRegistry.register(Pattern.class,
			(ValueSerializer<Pattern>) Pattern::pattern,
			new ValueDeserializer<Pattern>() {
				@Override
				public Pattern deserialize(Object raw, Type type) {
					try {
						return Pattern.compile(raw.toString());
					}
					catch (RuntimeException exception) {
						throw new IllegalArgumentException(
							"Cannot compile '" + raw + "' as a Pattern.", exception);
					}
				}
			});
	}
}