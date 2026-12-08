# Core Logging

Common Multiplatform logging facade and diagnostic wrappers based on Kermit.

## Quick Facts

- **Layer:** Foundational Core Library
- **Targets:** Android, JVM, JS, WasmJS, iOS
- **Key Gradle Dependencies:** Kermit logging

## Public API

- `AppLogger`: Application-wide Kermit logging facade (`init`, `v`, `d`, `i`, `w`, `e`).
- `kmpInspectorLogWriter()`: Expect/actual factory returning a platform `LogWriter` (KMP Inspector on Android/iOS, standard output on Desktop JVM, and browser `console.*` on JS/WasmJS).
