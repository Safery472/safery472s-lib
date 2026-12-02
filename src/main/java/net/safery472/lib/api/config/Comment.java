// Copyright 2026 Safery472
// SPDX-License-Identifier: Apache-2.0

package net.safery472.lib.api.config;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Attaches TOML comment lines to a config field.
 *
 * <p>The lines are emitted once, immediately before the field's entry, when
 * the owning section is written. They are not parsed back; existing comments
 * in the target file are preserved by the writer.</p>
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface Comment {
	/** Comment lines, without a leading {@code #}. */
	String[] value();
}