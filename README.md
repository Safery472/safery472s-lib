# Safery472's Lib

A Java library for Safery472's Minecraft mods.

## Features

**Config** — a reflection-based TOML configuration layer.

- Field binding with nested sections and array tables.
- Per-field codecs with sensible defaults.
- File-backed config roots with a validated, atomic lifecycle.
- Multi-config management through `ConfigManager`.

## Requirements

- Java 21 or newer.
- [tomlj](https://github.com/tomlj/tomlj) for TOML parsing and writing.
- [SLF4J](https://www.slf4j.org/) for logging.
- [JetBrains Annotations](https://github.com/JetBrains/java-annotations) for
  nullability annotations.

## License

Licensed under the Apache License, Version 2.0. See the file headers for the
SPDX identifier.