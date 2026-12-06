// Copyright 2026 Safery472
// SPDX-License-Identifier: Apache-2.0

package net.safery472.lib.api.config.internal;

import net.safery472.lib.api.config.ValueDeserializer;
import net.safery472.lib.api.config.ValueSerializer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Central lookup for type-directed codecs.
 *
 * <p>Lookups are exact-type only. {@link TomlBinder} consults this registry
 * after an explicit {@link net.safery472.lib.api.config.ValueCodec} on the
 * field and before the default codecs, so a registered type overrides the
 * default behavior without requiring an annotation on every field.</p>
 *
 * <p>Registering the same type twice replaces the previous pair. This is
 * intentional: a downstream mod can refine a built-in codec without
 * subclassing anything.</p>
 */
public final class CodecRegistry {
	/** Registered codec pairs, keyed by the target type. */
	private static final Map<Class<?>, Entry> REGISTRY = new ConcurrentHashMap<>();

	private CodecRegistry() {}

	/**
	 * Registers a codec pair for {@code type}.
	 *
	 * @param type         the target type
	 * @param serializer   serializer for the type, or {@code null} to fall
	 *                     back to the default for writes
	 * @param deserializer deserializer for the type, or {@code null} to fall
	 *                     back to the default for reads
	 */
	public static void register(
		@NotNull Class<?> type,
		@Nullable ValueSerializer<?> serializer,
		@Nullable ValueDeserializer<?> deserializer
	) {
		REGISTRY.put(type, new Entry(serializer, deserializer));
	}

	/** Returns the registered serializer for {@code type}, or {@code null}. */
	@Nullable
	public static ValueSerializer<?> serializerFor(@NotNull Class<?> type) {
		Entry entry = REGISTRY.get(type);
		return entry == null ? null : entry.serializer();
	}

	/** Returns the registered deserializer for {@code type}, or {@code null}. */
	@Nullable
	public static ValueDeserializer<?> deserializerFor(@NotNull Class<?> type) {
		Entry entry = REGISTRY.get(type);
		return entry == null ? null : entry.deserializer();
	}

	/** A registered codec pair; either side may be {@code null}. */
	private record Entry(ValueSerializer<?> serializer, ValueDeserializer<?> deserializer) {}
}