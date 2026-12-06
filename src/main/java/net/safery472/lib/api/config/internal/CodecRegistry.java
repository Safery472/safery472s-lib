// Copyright 2026 Safery472
// SPDX-License-Identifier: Apache-2.0

package net.safery472.lib.api.config.internal;

import net.safery472.lib.api.config.ValueDeserializer;
import net.safery472.lib.api.config.ValueSerializer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Type;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Central lookup for type-directed codecs.
 *
 * <p>Lookups have two directions:</p>
 * <ul>
 *   <li>{@link #deserializerFor(Class)} resolves a deserializer for the
 *       <em>declared</em> field type. An exact match wins; otherwise every
 *       registered type {@code c} with {@code target.isAssignableFrom(c)}
 *       becomes a candidate and the candidates are composed into a chain,
 *       tried from the most specific to the most general.</li>
 *   <li>{@link #serializerFor(Object)} resolves a serializer for the
 *       <em>runtime</em> value, walking {@code value.getClass()}, its
 *       superclasses and its interfaces breadth-first.</li>
 * </ul>
 *
 * <p>{@link #register} puts a codec into both lookups. {@link #registerExact}
 * puts a codec only into the exact-match lookup: use it for types whose
 * deserializer accepts almost any string ({@code Path}, {@code Pattern},
 * {@code Text}, {@code BlockPos}), so they do not shadow the defaults when a
 * broader type dispatches through the chain.</p>
 *
 * <p>{@link Object} is the universal supertype, so every registered
 * format-strict codec becomes a candidate. A field declared as
 * {@code Object} resolves a TOML string to the first format that accepts it
 * (UUID, Vec3d, Identifier in registration order) and leaves non-string
 * TOML values to the default deserializer, which returns them unchanged.</p>
 */
public final class CodecRegistry {
	/** Registered codec entries, keyed by the target type. */
	private static final Map<Class<?>, Entry> REGISTRY = new ConcurrentHashMap<>();

	/** Registration order per type, used as the sibling tie-breaker in chains. */
	private static final Map<Class<?>, Long> ORDER = new ConcurrentHashMap<>();

	private static final AtomicLong COUNTER = new AtomicLong();

	private CodecRegistry() {}

	/**
	 * Registers a codec that participates in both the exact-match lookup and
	 * the downward chain.
	 */
	public static void register(
		@NotNull Class<?> type,
		@Nullable ValueSerializer<?> serializer,
		@Nullable ValueDeserializer<?> deserializer
	) {
		REGISTRY.put(type, new Entry(serializer, deserializer, true));
		ORDER.put(type, COUNTER.incrementAndGet());
	}

	/**
	 * Registers a codec that participates only in the exact-match lookup. Use
	 * this for types whose deserializer accepts almost any input, so they do
	 * not shadow more specific candidates when a broader type dispatches
	 * through the chain.
	 */
	public static void registerExact(
		@NotNull Class<?> type,
		@Nullable ValueSerializer<?> serializer,
		@Nullable ValueDeserializer<?> deserializer
	) {
		REGISTRY.put(type, new Entry(serializer, deserializer, false));
		ORDER.put(type, COUNTER.incrementAndGet());
	}

	/**
	 * Returns a serializer for the runtime value, walking its type hierarchy
	 * breadth-first (the class itself, its superclass, its interfaces, then
	 * their supertypes).
	 */
	@Nullable
	public static ValueSerializer<?> serializerFor(@Nullable Object value) {
		if (value == null) return null;

		Deque<Class<?>> queue = new ArrayDeque<>();
		Set<Class<?>> visited = new HashSet<>();
		queue.add(value.getClass());

		while (!queue.isEmpty()) {
			Class<?> cls = queue.poll();
			if (!visited.add(cls)) continue;

			Entry entry = REGISTRY.get(cls);
			if (entry != null && entry.serializer() != null) return entry.serializer();

			if (cls.getSuperclass() != null) queue.add(cls.getSuperclass());
			Collections.addAll(queue, cls.getInterfaces());
		}
		return null;
	}

	/**
	 * Returns a deserializer for the declared field type.
	 *
	 * <p>An exact match wins. Otherwise the registered types assignable to
	 * {@code target} are composed into a chain ordered most-specific first;
	 * each step catches {@link IllegalArgumentException} and moves on. Returns
	 * {@code null} when nothing matches, so the caller can fall back to the
	 * default deserializer.</p>
	 */
	@Nullable
	public static ValueDeserializer<?> deserializerFor(@NotNull Class<?> target) {
		Entry exact = REGISTRY.get(target);
		if (exact != null && exact.deserializer() != null) return exact.deserializer();

		// Object is the universal supertype, so every registered format-strict
		// codec becomes a candidate. The chain falls through to
		// DefaultDeserializer, which hands back the raw TOML value for Object
		// fields, so a field declared as Object resolves a string to the first
		// format that accepts it and keeps non-string TOML values as-is.
		List<ValueDeserializer<?>> chain = new ArrayList<>();
		for (Class<?> candidate : chainCandidates(target)) {
			Entry entry = REGISTRY.get(candidate);
			if (entry != null && entry.deserializer() != null) chain.add(entry.deserializer());
		}

		if (chain.isEmpty()) return null;
		if (chain.size() == 1) return chain.getFirst();
		return new ChainDeserializer(chain);
	}

	/**
	 * Builds the ordered candidate list: subtypes before supertypes, siblings
	 * in registration order.
	 */
	private static List<Class<?>> chainCandidates(Class<?> target) {
		List<Class<?>> registered = new ArrayList<>();
		for (Map.Entry<Class<?>, Entry> entry : REGISTRY.entrySet()) {
			if (!entry.getValue().inChain()) continue;
			if (target.isAssignableFrom(entry.getKey())) registered.add(entry.getKey());
		}

		registered.sort(Comparator.comparingLong(c -> ORDER.getOrDefault(c, Long.MAX_VALUE)));

		List<Class<?>> chain = new ArrayList<>();
		for (Class<?> candidate : registered) {
			int insertAt = chain.size();
			for (int i = 0; i < chain.size(); i++) {
				if (chain.get(i).isAssignableFrom(candidate)) {
					insertAt = i;
					break;
				}
			}
			chain.add(insertAt, candidate);
		}
		return chain;
	}

	/** Registered entry; either side may be {@code null}. */
	private record Entry(
		ValueSerializer<?> serializer,
		ValueDeserializer<?> deserializer,
		boolean inChain
	) {}

	/** Composite deserializer that tries each step in order, swallowing IllegalArgumentException. */
	private record ChainDeserializer(List<ValueDeserializer<?>> steps)
		implements ValueDeserializer<Object> {
		@Override
		public Object deserialize(Object raw, Type type) {
			IllegalArgumentException last = null;
			for (ValueDeserializer<?> step : steps) {
				try {
					return step.deserialize(raw, type);
				}
				catch (IllegalArgumentException exception) {
					last = exception;
				}
			}
			throw new IllegalArgumentException(
				"Cannot deserialize '" + raw + "' as " + type.getTypeName() + ".", last);
		}
	}
}