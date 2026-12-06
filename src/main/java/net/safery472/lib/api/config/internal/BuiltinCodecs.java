// Copyright 2026 Safery472
// SPDX-License-Identifier: Apache-2.0

package net.safery472.lib.api.config.internal;

import net.safery472.lib.api.config.ValueDeserializer;
import net.safery472.lib.api.config.ValueSerializer;
import org.jetbrains.annotations.NotNull;

import java.lang.reflect.Type;
import java.nio.file.Path;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Built-in codecs for types that are common in configs.
 *
 * <p>Chain participants are registered with {@link CodecRegistry#register}:
 * their deserializers reject malformed input, so trying them in sequence
 * during a downward dispatch cannot accidentally claim a value meant for a
 * more general type. Exact-only codecs are registered with
 * {@link CodecRegistry#registerExact}: their deserializers accept almost any
 * input, so they are kept out of the chain to avoid shadowing more specific
 * candidates.</p>
 *
 * <p>The Minecraft entries are resolved reflectively so this class can be
 * loaded outside a Minecraft runtime. {@link #register()} is safe to call
 * unconditionally; it skips the Minecraft entries when those classes are not
 * on the classpath.</p>
 */
public final class BuiltinCodecs {
	private BuiltinCodecs() {}

	/** Registers the Java-side codecs. Always safe to call. */
	public static void registerJava() {
		registerJavaUuid();
		registerJavaPath();
		registerJavaPattern();
	}

	/**
	 * Registers the Minecraft-side codecs, skipping the whole batch when the
	 * Minecraft classes are not on the classpath. Reflective access is used so
	 * the class itself loads in a plain Java environment.
	 */
	public static void registerMinecraft() {
		try {
			Class<?> identifier = Class.forName("net.minecraft.util.Identifier");
			Class<?> vec3d = Class.forName("net.minecraft.util.math.Vec3d");
			Class<?> blockPos = Class.forName("net.minecraft.util.math.BlockPos");
			Class<?> text = Class.forName("net.minecraft.text.Text");

			// Vec3d -> Identifier: format strictness decreases, so a
			// comma-separated number triple resolves to Vec3d before the more
			// permissive Identifier grammar gets a chance at it.
			registerVec3d(vec3d);
			registerIdentifier(identifier);
			registerBlockPos(blockPos);
			registerText(text);
		}
		catch (ClassNotFoundException ignored) {
			// Not running on a Minecraft classpath; Java-side entries are enough.
		}
	}

	/** Convenience: registers both batches. */
	public static void register() {
		registerJava();
		registerMinecraft();
	}

	// ==================== Java-side entries ====================

	private static void registerJavaUuid() {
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

	private static void registerJavaPath() {
		CodecRegistry.registerExact(Path.class,
			(ValueSerializer<Path>) Path::toString,
			new ValueDeserializer<Path>() {
				@Override
				public Path deserialize(Object raw, Type type) {
					return Path.of(raw.toString());
				}
			});
	}

	private static void registerJavaPattern() {
		CodecRegistry.registerExact(Pattern.class,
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

	// ==================== Minecraft-side entries ====================

	private static void registerIdentifier(Class<?> type) {
		CodecRegistry.register(type,
			(ValueSerializer<Object>) Object::toString,
			(@NotNull Object raw, @NotNull Type ignored) -> {
				try {
					java.lang.reflect.Method tryParse = type.getMethod("tryParse", String.class);
					Object parsed = tryParse.invoke(null, raw.toString());
					if (parsed == null) {
						throw new IllegalArgumentException(
							"Cannot parse '" + raw + "' as an Identifier; expected <namespace>:<path>.");
					}
					return parsed;
				}
				catch (ReflectiveOperationException exception) {
					throw new IllegalStateException("Cannot invoke Identifier.tryParse.", exception);
				}
			});
	}

	private static void registerVec3d(Class<?> type) {
		CodecRegistry.register(type,
			(ValueSerializer<Object>) vec -> {
				try {
					double x = (double) type.getField("x").get(vec);
					double y = (double) type.getField("y").get(vec);
					double z = (double) type.getField("z").get(vec);
					return x + "," + y + "," + z;
				}
				catch (ReflectiveOperationException exception) {
					throw new IllegalStateException("Cannot read Vec3d fields.", exception);
				}
			},
			(@NotNull Object raw, @NotNull Type ignored) -> {
				String[] parts = raw.toString().split(",");
				if (parts.length != 3) {
					throw new IllegalArgumentException(
						"Cannot parse '" + raw + "' as a Vec3d; expected x,y,z.");
				}
				try {
					java.lang.reflect.Constructor<?> ctor =
						type.getConstructor(double.class, double.class, double.class);
					return ctor.newInstance(
						Double.parseDouble(parts[0].trim()),
						Double.parseDouble(parts[1].trim()),
						Double.parseDouble(parts[2].trim()));
				}
				catch (ReflectiveOperationException exception) {
					throw new IllegalArgumentException(
						"Cannot parse '" + raw + "' as a Vec3d; expected x,y,z.", exception);
				}
			});
	}

	private static void registerBlockPos(Class<?> type) {
		CodecRegistry.registerExact(type,
			(ValueSerializer<Object>) pos -> {
				try {
					long packed = (long) type.getMethod("asLong").invoke(pos);
					return Long.toString(packed);
				}
				catch (ReflectiveOperationException exception) {
					throw new IllegalStateException("Cannot invoke BlockPos.asLong.", exception);
				}
			},
			(@NotNull Object raw, @NotNull Type ignored) -> {
				try {
					long packed = Long.parseLong(raw.toString().trim());
					java.lang.reflect.Method fromLong = type.getMethod("fromLong", long.class);
					return fromLong.invoke(null, packed);
				}
				catch (ReflectiveOperationException | NumberFormatException exception) {
					throw new IllegalArgumentException(
						"Cannot parse '" + raw + "' as a BlockPos; expected a packed long.", exception);
				}
			});
	}

	private static void registerText(Class<?> type) {
		CodecRegistry.registerExact(type,
			text -> {
				try {
					return type.getMethod("getString").invoke(text);
				}
				catch (ReflectiveOperationException exception) {
					throw new IllegalStateException("Cannot invoke Text.getString.", exception);
				}
			},
			(@NotNull Object raw, @NotNull Type ignored) -> {
				try {
					java.lang.reflect.Method literal = type.getMethod("literal", String.class);
					return literal.invoke(null, raw.toString());
				}
				catch (ReflectiveOperationException exception) {
					throw new IllegalStateException("Cannot invoke Text.literal.", exception);
				}
			});
	}
}