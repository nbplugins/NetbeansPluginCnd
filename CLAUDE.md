# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project

Port of the Apache NetBeans C/C++ support (CND) from the upstream Ant build to standalone Maven modules built against released NetBeans artifacts (`netbeans.version` in the root `pom.xml`, Java 17 target). The port is incomplete.

`submodules/NetbeansCnd` is apache/netbeans, branch `cnd`: the reference for the original code. Each `cnd/<module>` mirrors `submodules/NetbeansCnd/cnd/<module>`; take missing sources, manifests, module dependencies and tests from there. It is not part of the Maven build.

## Build

    mvn compile                          # all modules listed in the root pom
    mvn compile -pl cnd/cnd.utils -am    # one module and its in-reactor dependencies
    mvn install                          # also puts the module jars into ~/.m2

There are no tests and no lint configuration. Upstream tests (`submodules/NetbeansCnd/cnd/<module>/test`) have not been ported.

### The reactor is not self-contained

`cnd.lexer`, `cnd.makeproject`, `cnd.makeproject.ui`, `cnd.remote`, `cnd.remote.ui`, `cnd.remote.projectui` and `cnd.kit` are not listed in the root `<modules>`, yet listed modules depend on some of them (e.g. `cnd.editor` on `cnd.lexer`, `cnd.lsp` on `cnd.makeproject`). Those dependencies resolve from snapshot jars already in `~/.m2`, which may be stale: `-am` will not rebuild them, and a machine with an empty `~/.m2` cannot resolve them. A successful build therefore does not show that all sources compile.

## Architecture

- `cnd/` holds the CND modules. Rough layering: `cnd.utils`, `cnd.dwarfdump`, `cnd.lexer` at the bottom; then `cnd.api.*`, `cnd.toolchain`, `cnd` and `cnd.source`; then `cnd.makeproject`, the `*.ui` modules and `cnd.editor`; debuggers (`cnd.debugger.common2` → `gdb2`), `cnd.remote*`, `cnd.lsp` and `cnd.meson` on top. `cnd.kit` only aggregates.
- `NetbeansOldInternals/` holds hand-written stand-ins for NetBeans APIs that are not available as released artifacts (`dlight.libs.common`, `dlight.remote.stub`, `project`). They reuse the real `org.netbeans.*` / `org.openide.*` package names and contain only what CND needs to compile. A "cannot find symbol" on such a class is normally fixed by adding the signature there, not by changing CND code.
- Dependency versions belong in the root `dependencyManagement`; several module POMs still repeat them inline.

## Pitfalls

- Two source layouts exist. Some modules have packages directly under `src/main/java/org/...`; most have an extra level, `src/main/java/src/org/...`. Check before adding a file.
- Resources (`Bundle.properties`, `layer.xml`, icons) sit next to the Java sources, and only a few POMs declare `<resources>` (e.g. `cnd.utils`). In the other modules the Maven build leaves them out of the output. Compiling does not show that a module works inside the IDE.
- Only `cnd.utils` wires a `META-INF/MANIFEST.MF` into the jar; the other modules have no NetBeans module manifest yet.
- Module POMs use `org.apache.netbeans.utilities:nbm-maven-plugin` without a version. The `pluginManagement` entry in the root POM names `org.codehaus.mojo:nbm-maven-plugin`, so its configuration does not apply to them.
