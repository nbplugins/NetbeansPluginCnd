# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project

Port of the Apache NetBeans C/C++ support (CND) from the upstream Ant build to standalone Maven modules built against released NetBeans artifacts (`netbeans.version` in the root `pom.xml`, Java 17 target). The port is incomplete.

The original code is apache/netbeans, branch `cnd` (ported from revision `f04505c1e7`); a local clone is in `~/tmp/netbeans/NetBeans`, remote branch `apache/cnd`. Each `cnd/<module>` mirrors `cnd/<module>` there; take missing sources, manifests, module dependencies and tests from it, for example `git -C ~/tmp/netbeans/NetBeans show apache/cnd:cnd/cnd.utils/manifest.mf`.

## Build

    mvn package                          # builds the plugin: Nbm/target/*.nbm
    mvn compile -pl cnd/cnd.utils -am    # one module and its in-reactor dependencies
    mvn package -P release               # also a sources jar of all modules in Nbm/target

There are no tests and no lint configuration. Upstream tests (`cnd/<module>/test`) have not been ported.

Remote development (`cnd.remote`, `cnd.remote.ui`, `cnd.remote.projectui`) was removed on purpose: do not port it back.

## Releases

GitHub only (`.github/workflows/build.yml`, `build-scripts/autotag.sh`), releases are published on `nbplugins/NetbeansPluginCnd`. The scheme is that of NetbeansPluginKotlin.

CI computes the version from git tags: the base tag `MAJOR.MINOR` plus the commit count, or the last release tag `MAJOR.MINOR.N` plus the commits after it. The POMs hold `MAJOR.MINOR.0-SNAPSHOT`, of which CI reads only `MAJOR.MINOR`. Change it only with Maven, never by hand:

    mvn versions:set -DnewVersion=0.2.0-SNAPSHOT -DgenerateBackupPoms=false

- Starting a release is only that bump: CI creates the base tag.
- Finishing a release is only adding the heading `# MAJOR.MINOR` or `# MAJOR.MINOR (YYYY-MM-DD)`, matching the POM, to `CHANGELOG.md`; commit it as "Requested release MAJOR.MINOR". CI then tags, publishes a GitHub release and renames the heading to `MAJOR.MINOR.N`.

`CHANGELOG.md`: during development add bullets at the very top, newest first, without a heading. Each starts with a past-tense verb, describes the change as the user sees it and is committed together with that change. Every user-visible change needs one; refactorings, CI changes and fixes of unreleased features do not. A later change of an unreleased feature updates its bullet.

Commit subjects start with a past-tense verb too.

## Architecture

- There is one NetBeans module, `Nbm` (`io.github.nbplugins.cnd`). The `cnd/*` and `dlight/*` jars are its `Class-Path` extensions and have no module manifest; the list is in `Nbm/pom.xml`.
- To ship another module: add it to the dependencies of `Nbm/pom.xml` together with the NetBeans APIs it uses (only direct dependencies reach `OpenIDE-Module-Module-Dependencies`), merge its upstream `layer.xml` into `Nbm/src/main/resources/io/github/nbplugins/cnd/nbm/layer.xml` (relative `url=` become `nbres:/...`), and call its upstream `ModuleInstall` from an installer in `Nbm`.
- Annotation registrations in an extension jar (`META-INF/generated-layer.xml`, `META-INF/services`) are picked up by NetBeans. The compiler needs `<proc>full</proc>` (root POM); do not write `Bundle.java` by hand.
- `cnd/` holds the CND modules. Rough layering: `cnd.utils`, `cnd.lexer` at the bottom; then `cnd.api.*`, `cnd.toolchain`, `cnd` and `cnd.source`; then `cnd.makeproject`, the `*.ui` modules and `cnd.editor`; debuggers, `cnd.lsp` and `cnd.meson` on top.
- `dlight/` holds upstream dlight sources that NetBeans releases do not provide. There are no hand-written API stubs: take a missing API from a NetBeans release or from the original code, do not imitate it.
- APIs that NetBeans opens to listed friends only need an implementation dependency (`moduleDependencies` in `Nbm/pom.xml`). That works for modules with a fixed implementation version (`dlight.*`), not for those whose version is the IDE build hash (`terminal`, `terminal.nb`, `terminalemulator`, `options.editor`): never declare such a dependency on the latter. The plugin gets these modules through `FriendAccess`, which adds it to their friend lists by reflection from `CndInstaller.validate()`.
- A missing direct dependency shows only at run time (`NoClassDefFoundError`), also for classes that compile through a transitive one.
- There is no remote support, so the only build host is the local one, provided by the dummy list in `cnd.api.remote` `ServerList`.
- Files that upstream ships next to a module (`release/`) go to `Nbm/src/main/release`; the executable bit is set by `CndInstaller.restored()`.
- Version numbers are properties of the root POM. Every dependency, including the modules of this project, is declared in the root `dependencyManagement`; module POMs name dependencies without a version. Dependency lists are split by blank lines into the groups standard (java/javax), external, NetBeans and own modules, each sorted by `groupId` and `artifactId`.

## Code model

`cnd.lsp` runs `clangd` (found on the `PATH` unless configured) through the NetBeans `lsp.client`, and writes `compile_commands.json` into the project directory, replacing an existing one. Semantic highlighting takes its colours from the `mod-<clangd token type>[-declaration]` categories.

Colours (`cnd.editor` `resources/cplusplus`): the standard profiles repeat the released CND (`Netbeans-CC-fontsColors.xml`, and `*-CC-semanticColors.xml` taken from the removed `cnd.modelutil`); the "C/C++ Modern" profile (`Modern-CC-fontsColors.xml`) has the colours of the `cnd` branch. A new category in any of the former needs an entry in the latter, possibly an empty one: a profile takes what it lacks from the `NetBeans` profile. `lsp.client` caches semantic colours, so a profile change shows fully only after an IDE restart.

The `cnd.highlight` and `cnd.modelutil` sources are in the history of the original code before commit `d84e125315`.

The sources of NetBeans itself (including `ide/lsp.client`) are in the same clone.

## Naming

- New classes go to `io.github.nbplugins.cnd.<submodule code>` plus a functional subpackage. The code is the directory name without `cnd.` (`cnd.debugger.gdb2` → `...cnd.debugger.gdb2`, `Nbm` → `...cnd.nbm`, the module `cnd` → `...cnd.core`).
- Upstream classes without substantial changes stay in `org.netbeans.*`. A substantially changed class moves to the new package and names the original in its comment: `Based on {@code org.netbeans.modules.cnd.<...>.Foo} (apache/netbeans, branch cnd).` Update references in `layer.xml`, manifests and `META-INF/services`. Build-only edits (imports, annotations, replaced API calls) are not substantial.
- A test mirrors the package of its class: `Foo` → `FooTest`.

## Copyright headers

Modified or repackaged upstream files keep the ASF header and get `Modifications Copyright <year> nbplugins contributors` after it; new files get the nbplugins Apache 2.0 header; unmodified upstream files stay untouched. `build-scripts/update-copyright.py` (pre-commit hook and CI) does this for Java files changed since `main`; other file types are edited by hand.

## Pitfalls

- Sources are in `src/main/java`, everything else except `.form` files in `src/main/resources`.
- A `#key` in an annotation must not come from a hand-written `Bundle.properties` in a package that also has `@Messages`: the build then depends on the classpath order. Declare the key in `@Messages`.
- Compiling does not show that a module works inside the IDE: missing friend access, resources or release files appear only at run time. Check on a test machine, not on the developer desktop, in an IDE with a fresh `--userdir` and without system `cnd`, `cndext` and `dlight` clusters. On a display without a window manager click into the editor: `lsp.client` opens a document in the language server only on a focus event.
