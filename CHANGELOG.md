# Changelog

All notable changes to this project are documented in this file.

The format is based on Keep a Changelog, and this project adheres to
Semantic Versioning.

## [Unreleased]

### Added

- Introduced a reflection-based TOML configuration binding layer that maps
  `ConfigSection` fields to and from TOML tables.
- Added `ConfigSection` / `Config`: a section base class and a file-backed
  root with an explicit `init/load/refresh/save` lifecycle.
- Added `ConfigManager`: a registry that fans lifecycle calls out to
  registered roots.
- Added `TomlBinder`: iterative write/read traversal using an explicit stack;
  the entry prefix is resolved once so field keys stay relative to the table
  being visited.
- Added `ValueCodec` / `ValueSerializer` / `ValueDeserializer`: per-field
  codec hooks.
- Added `DefaultSerializer` / `DefaultDeserializer`: stateless singleton
  fallback codecs covering primitives and boxes, `String`, `Character`,
  `Enum`, `java.time` types, Java arrays, `List`, and `Map`; used whenever a
  field declares no custom codec.
- Added `@Comment` / `@Ignore`: field-level TOML comments and opt-out.
- Added Javadoc and `package-info` for both the public and internal packages.

### Notes

- The TOML layout produced by this release is the initial contract.
- Any earlier prototype was local only and was never committed, so there is
  no prior layout to migrate from.

[Unreleased]: https://github.com/Safery472/safery472s-lib/compare/HEAD