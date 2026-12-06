// Copyright 2026 Safery472
// SPDX-License-Identifier: Apache-2.0

package net.safery472.lib.api.config.internal;

import net.safery472.lib.api.config.ConfigSection;
import net.safery472.lib.api.config.DefaultDeserializer;
import net.safery472.lib.api.config.DefaultSerializer;
import net.safery472.lib.api.config.ValueDeserializer;
import net.safery472.lib.api.config.ValueSerializer;
import org.tomlj.MutableTomlKeyValue;
import org.tomlj.MutableTomlTable;
import org.tomlj.TomlArray;
import org.tomlj.TomlTable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Reflection-based binder that maps {@link ConfigSection} fields to and from
 * TOML tables.
 *
 * <p>Scalar fields are resolved through three layers, in order: an explicit
 * {@link net.safery472.lib.api.config.ValueCodec} on the field, a codec
 * registered in {@link CodecRegistry} for the declared field type, and
 * finally {@link DefaultSerializer} / {@link DefaultDeserializer}. Nested
 * sections, section lists and section maps are handled structurally and never
 * go through a codec.</p>
 */
public final class TomlBinder {
	/** Utility class; not instantiable. */
	private TomlBinder() {}

	/** Internal task for the iterative write traversal. */
	private record WriteTask(ConfigSection section, MutableTomlTable table) {}

	/** Internal task for flattening a section into a plain map (for array tables). */
	private record MapTask(ConfigSection section, Map<String, Object> map) {}

	/**
	 * Internal task for the iterative read traversal. Reading never mutates
	 * the source table, so a plain {@link TomlTable} is enough; the
	 * {@link #read} entry point still accepts a {@link MutableTomlTable} and
	 * hands it over unchanged.
	 */
	private record ReadTask(ConfigSection section, TomlTable source) {}

	/**
	 * Writes the fields of the given section into the target TOML table.
	 *
	 * <p>{@code prefix} is resolved once against {@code target}; the section is
	 * written into that sub-table. Field keys inside are always relative to the
	 * table currently being visited.</p>
	 */
	public static void write(ConfigSection section, MutableTomlTable target, String prefix) {
		MutableTomlTable table = target;
		if (prefix != null && !prefix.isEmpty()) {
			if (table.getTable(prefix) == null) {
				table.set(prefix, MutableTomlTable.create());
			}
			table = table.getTable(prefix);
		}

		Deque<WriteTask> stack = new ArrayDeque<>();
		stack.push(new WriteTask(section, table));

		while (!stack.isEmpty()) {
			WriteTask task = stack.pop();
			List<WriteTask> subTasks = new ArrayList<>();

			for (ConfigField field : ConfigFieldScanner.fieldsOf(task.section().getClass())) {
				String key = field.name();

				try {
					Object raw = field.field().get(task.section());
					if (raw == null) continue;

					switch (field.kind()) {
						case SECTION -> {
							MutableTomlTable sub = task.table().getTable(key);
							if (sub == null) {
								task.table().set(key, MutableTomlTable.create());
								sub = task.table().getTable(key);
							}
							subTasks.add(new WriteTask((ConfigSection) raw, sub));
						}
						case SECTION_LIST -> {
							List<?> list = (List<?>) raw;
							List<Map<String, Object>> entries = new ArrayList<>(list.size());
							for (Object item : list) {
								if (item instanceof ConfigSection element) {
									entries.add(sectionToMap(element));
								}
							}
							task.table().set(key, entries);
						}
						case SECTION_MAP -> {
							Map<?, ?> map = (Map<?, ?>) raw;
							Map<String, Map<String, Object>> entries = new LinkedHashMap<>(map.size());
							for (Map.Entry<?, ?> entry : map.entrySet()) {
								if (entry.getValue() instanceof ConfigSection element) {
									entries.put(String.valueOf(entry.getKey()), sectionToMap(element));
								}
							}
							task.table().set(key, entries);
						}
						case SCALAR -> {
							Object value = applySerializer(field, raw);
							if (value == null) continue;
							task.table().set(key, value);
						}
					}

					if (field.comment().length > 0 && !hasComment(task.table(), key)) {
						for (String line : field.comment()) {
							task.table().addComment(line);
						}
					}
				}
				catch (IllegalAccessException exception) {
					throw new IllegalStateException("Cannot read field '" + field.name() + "'.", exception);
				}
			}

			for (int i = subTasks.size() - 1; i >= 0; i--) {
				stack.push(subTasks.get(i));
			}
		}
	}

	/**
	 * Flattens a section into a plain map so the TOML writer can emit it as an
	 * array-of-tables element or as a named child sub-table. Uses the same
	 * explicit-stack traversal as the write path, so deeply nested entries do
	 * not recurse on the JVM stack.
	 */
	private static Map<String, Object> sectionToMap(ConfigSection section) {
		Map<String, Object> root = new LinkedHashMap<>();
		Deque<MapTask> stack = new ArrayDeque<>();
		stack.push(new MapTask(section, root));

		while (!stack.isEmpty()) {
			MapTask task = stack.pop();

			for (ConfigField field : ConfigFieldScanner.fieldsOf(task.section().getClass())) {
				String key = field.name();

				try {
					Object raw = field.field().get(task.section());
					if (raw == null) continue;

					switch (field.kind()) {
						case SECTION -> {
							Map<String, Object> sub = new LinkedHashMap<>();
							task.map().put(key, sub);
							stack.push(new MapTask((ConfigSection) raw, sub));
						}
						case SECTION_LIST -> {
							List<?> list = (List<?>) raw;
							List<Map<String, Object>> entries = new ArrayList<>(list.size());
							task.map().put(key, entries);
							for (Object item : list) {
								if (item instanceof ConfigSection element) {
									Map<String, Object> sub = new LinkedHashMap<>();
									entries.add(sub);
									stack.push(new MapTask(element, sub));
								}
							}
						}
						case SECTION_MAP -> {
							Map<?, ?> map = (Map<?, ?>) raw;
							Map<String, Map<String, Object>> entries = new LinkedHashMap<>(map.size());
							task.map().put(key, entries);
							for (Map.Entry<?, ?> entry : map.entrySet()) {
								if (entry.getValue() instanceof ConfigSection element) {
									Map<String, Object> sub = new LinkedHashMap<>();
									entries.put(String.valueOf(entry.getKey()), sub);
									stack.push(new MapTask(element, sub));
								}
							}
						}
						case SCALAR -> {
							Object value = applySerializer(field, raw);
							if (value != null) {
								task.map().put(key, value);
							}
						}
					}
				}
				catch (IllegalAccessException exception) {
					throw new IllegalStateException("Cannot read field '" + field.name() + "'.", exception);
				}
			}
		}

		return root;
	}

	/**
	 * Reads values from the source TOML table into the fields of the given section.
	 *
	 * <p>{@code prefix} is resolved once against {@code source}; values are read
	 * from that sub-table. Field keys inside are always relative to the table
	 * currently being visited. Missing tables/keys are skipped, and nested
	 * sections are populated in place so externally held references stay valid
	 * across reloads. For a section list or section map, an existing element
	 * instance is reused when its type still matches the declared value type;
	 * otherwise a fresh instance is created.</p>
	 */
	public static void read(ConfigSection section, MutableTomlTable source, String prefix) {
		TomlTable table = source;
		if (prefix != null && !prefix.isEmpty()) {
			table = table.getTable(prefix);
			if (table == null) return;
		}

		Deque<ReadTask> stack = new ArrayDeque<>();
		stack.push(new ReadTask(section, table));

		while (!stack.isEmpty()) {
			ReadTask task = stack.pop();
			List<ReadTask> subTasks = new ArrayList<>();

			for (ConfigField field : ConfigFieldScanner.fieldsOf(task.section().getClass())) {
				String key = field.name();

				try {
					switch (field.kind()) {
						case SECTION -> {
							TomlTable sub = task.source().getTable(key);
							if (sub == null) continue;

							ConfigSection current = (ConfigSection) field.field().get(task.section());
							if (current == null) {
								current = (ConfigSection) field.field().getType()
									.getDeclaredConstructor().newInstance();
								field.field().set(task.section(), current);
							}
							subTasks.add(new ReadTask(current, sub));
						}
						case SECTION_LIST -> {
							Object raw = task.source().get(key);
							if (raw == null) continue;
							List<?> sourceList = asList(raw);
							Class<?> elementType = field.elementType();
							if (sourceList == null || elementType == null) continue;

							Object existingRaw = field.field().get(task.section());
							List<Object> existing = existingRaw instanceof List<?> previous
								? new ArrayList<>(previous) : List.of();

							List<Object> result = new ArrayList<>(sourceList.size());
							for (int i = 0; i < sourceList.size(); i++) {
								if (!(sourceList.get(i) instanceof TomlTable sub)) continue;

								Object instance = i < existing.size() && elementType.isInstance(existing.get(i))
									? existing.get(i)
									: elementType.getDeclaredConstructor().newInstance();
								result.add(instance);
								subTasks.add(new ReadTask((ConfigSection) instance, sub));
							}
							field.field().set(task.section(), result);
						}
						case SECTION_MAP -> {
							Object raw = task.source().get(key);
							if (!(raw instanceof TomlTable mapSource)) continue;
							Class<?> valueType = field.mapValueType();
							if (valueType == null) continue;

							Object existingRaw = field.field().get(task.section());
							Map<?, ?> existing = existingRaw instanceof Map<?, ?> previous
								? previous : Map.of();

							Map<String, Object> result = new LinkedHashMap<>();
							for (String subKey : mapSource.keySet()) {
								if (!(mapSource.get(subKey) instanceof TomlTable sub)) continue;

								Object previous = existing.get(subKey);
								Object instance = valueType.isInstance(previous)
									? previous
									: valueType.getDeclaredConstructor().newInstance();
								result.put(subKey, instance);
								subTasks.add(new ReadTask((ConfigSection) instance, sub));
							}
							field.field().set(task.section(), result);
						}
						case SCALAR -> {
							Object raw = task.source().get(key);
							if (raw == null) continue;
							Object value = applyDeserializer(field, raw);
							if (value != null) {
								field.field().set(task.section(), value);
							}
						}
					}
				}
				catch (ReflectiveOperationException exception) {
					throw new IllegalStateException("Cannot set field " + field.name(), exception);
				}
			}

			for (int i = subTasks.size() - 1; i >= 0; i--) {
				stack.push(subTasks.get(i));
			}
		}
	}

	/** Normalizes the value the TOML parser returns for an array. */
	private static List<?> asList(Object raw) {
		if (raw instanceof List<?> list) return list;
		if (raw instanceof TomlArray array) return array.toList();
		return null;
	}

	/**
	 * Resolves the serializer in three layers: explicit field codec, registry
	 * lookup for the runtime value's type, then the default serializer.
	 */
	@SuppressWarnings("unchecked")
	private static Object applySerializer(ConfigField field, Object raw) {
		ValueSerializer<?> serializer = field.serializer();
		if (serializer == null) {
			serializer = CodecRegistry.serializerFor(raw);
		}
		if (serializer == null) {
			return DefaultSerializer.INSTANCE.serialize(raw);
		}
		return ((ValueSerializer<Object>) serializer).serialize(raw);
	}

	/**
	 * Resolves the deserializer in three layers: explicit field codec, registry
	 * lookup for the declared field type (with subtype-chain dispatch), then
	 * the default deserializer.
	 */
	private static Object applyDeserializer(ConfigField field, Object raw) {
		ValueDeserializer<?> deserializer = field.deserializer();
		if (deserializer == null) {
			deserializer = CodecRegistry.deserializerFor(field.field().getType());
		}
		if (deserializer == null) {
			return DefaultDeserializer.INSTANCE.deserialize(raw, field.field().getType());
		}
		return deserializer.deserialize(raw, field.field().getType());
	}

	/** Returns whether the entry at the given key already carries comments. */
	private static boolean hasComment(MutableTomlTable table, String key) {
		MutableTomlKeyValue entry = table.entry(key);
		if (entry == null) return false;
		return !entry.comments().isEmpty();
	}

	/** Public entry point for {@link ConfigSection#toMap()}. */
	public static Map<String, Object> toMap(ConfigSection section) {
		return sectionToMap(section);
	}
}