# Android compatibility policy

Redus targets Android phones, not generic Linux distributions. Runtime availability is determined on the actual device and Android version.

| Workload | Initial status | Notes |
| --- | --- | --- |
| Static HTML/CSS/JS | First hosting target | Redus can serve files without launching a language runtime. |
| Rust executable | Planned | Requires an Android-compatible build for the device ABI and a tested process strategy. |
| Node.js | Research | Requires a compatible runtime distribution and process/lifecycle testing. |
| Python | Research | Interpreter packaging, native wheels, and storage need validation. |
| Java server | Research | Android's app runtime is not automatically a general server JDK. |
| Go executable | Research | Must be built for Android and tested under app sandbox constraints. |
| SQLite | First database target | File-based database; per-project storage and backup rules required. |
| PostgreSQL / MySQL | Research | Server processes are resource-heavy; support is not promised until tested. |
| Redis | Research | Memory use and Android lifecycle behavior need careful evaluation. |

## Required checks before enabling a runtime

1. Confirm the device ABI and Android API level.
2. Verify the runtime binary or library is legally and technically distributable.
3. Test execution under the app's sandbox and SELinux policy.
4. Test foreground/background behavior and process recovery.
5. Apply project storage boundaries and port restrictions.
6. Measure memory, CPU, battery, and thermal impact on representative devices.

A runtime shown as unavailable must not be presented as installable or supported merely because an adapter exists in source code.
