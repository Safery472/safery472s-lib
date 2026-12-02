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

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Reflection-based binder that maps {@link ConfigSection} fields to and from
 * TOML tables.
 *
 * <p>Scalar fields annotated with {@link net.safery472.lib.api.config.ValueCodec}
 * are converted through the configured {@link ValueSerializer} (on write) or
 * {@link ValueDeserializer} (on read). Fields without a codec fall back to
 * {@link DefaultSerializer} / {@link DefaultDeserializer}. Nested sections are
 * always handled structurally and ignore codecs.</p>
 */
public final class TomlBinder {
	/** Utility class; not instantiable. */
	private TomlBinder() {}

	private static final DefaultSerializer DEFAULT_SERIALIZER = new DefaultSerializer();
	private static final DefaultDeserializer DEFAULT_DESERIALIZER = new DefaultDeserializer();

	/** Internal task for the iterative write traversal. */
	private record WriteTask(ConfigSection section, MutableTomlTable table) {}

	/** Internal task for the iterative read traversal. */
	private record ReadTask(ConfigSection section, MutableTomlTable source) {}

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
					Object value = field.field().get(task.section());
					if (value == null) continue;

					if (field.section()) {
						if (task.table().getTable(key) == null) {
							task.table().set(key, MutableTomlTable.create());
						}
						MutableTomlTable sub = task.table().getTable(key);
						subTasks.add(new WriteTask((ConfigSection) value, sub));
					}
					else {
						Object serialized = applySerializer(field, value);
						if (serialized == null) continue;
						task.table().set(key, serialized);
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
	 * Reads values from the source TOML table into the fields of the given section.
	 *
	 * <p>{@code prefix} is resolved once against {@code source}; values are read
	 * from that sub-table. Field keys inside are always relative to the table
	 * currently being visited. Missing tables/keys are skipped, and nested
	 * sections are populated in place so externally held references stay valid
	 * across reloads.</p>
	 */
	public static void read(ConfigSection section, MutableTomlTable source, String prefix) {
		MutableTomlTable table = source;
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
					if (field.section()) {
						MutableTomlTable sub = task.source().getTable(key);
						if (sub == null) continue;

						ConfigSection current = (ConfigSection) field.field().get(task.section());
						if (current == null) {
							current = (ConfigSection) field.field().getType()
								.getDeclaredConstructor().newInstance();
							field.field().set(task.section(), current);
						}
						subTasks.add(new ReadTask(current, sub));
					}
					else {
						Object raw = task.source().get(key);
						if (raw == null) continue;
						Object converted = applyDeserializer(field, raw);
						if (converted != null) {
							field.field().set(task.section(), converted);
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

	/** Applies the field's serializer, or the default one when none is configured. */
	@SuppressWarnings("unchecked")
	private static Object applySerializer(ConfigField field, Object value) {
		ValueSerializer<?> serializer = field.serializer();
		if (serializer == null) {
			return DEFAULT_SERIALIZER.serialize(value);
		}
		return ((ValueSerializer<Object>) serializer).serialize(value);
	}

	/** Applies the field's deserializer, or the default one when none is configured. */
	private static Object applyDeserializer(ConfigField field, Object raw) {
		ValueDeserializer<?> deserializer = field.deserializer();
		if (deserializer == null) {
			return DEFAULT_DESERIALIZER.deserialize(raw, field.field().getType());
		}
		return deserializer.deserialize(raw, field.field().getType());
	}

	/** Returns whether the entry at the given key already carries comments. */
	private static boolean hasComment(MutableTomlTable table, String key) {
		MutableTomlKeyValue entry = table.entry(key);
		if (entry == null) return false;
		return !entry.comments().isEmpty();
	}
}