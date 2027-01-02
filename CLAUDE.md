# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project

Port of the Apache NetBeans C/C++ support (CND) from the upstream Ant build to Maven modules built against released NetBeans artifacts (`netbeans.version` in the root `pom.xml`, Java 17 target). The port is incomplete.

The original code is the [`cnd` branch of apache/netbeans](https://github.com/apache/netbeans/tree/cnd); it was ported from revision `f04505c1e7`. It is not a part of this repository: clone it separately. Each `cnd/<module>` mirrors `cnd/<module>` there; take missing sources, manifests, module dependencies and tests from it. The same repository has the sources of NetBeans itself (for example `ide/lsp.client`); read the release that matches `netbeans.version`.

Remote development (`cnd.remote`, `cnd.remote.ui`, `cnd.remote.projectui`) was removed on purpose: do not port it back. The old C/C++ parser and its semantic highlighter are replaced by `clangd`.

## Build

    mvn package                          # builds the plugin: Nbm/target/*.nbm
    mvn compile -pl cnd/cnd.utils -am    # one module and its in-reactor dependencies
    mvn package -P release               # also a sources jar of all modules and a javadoc jar in Nbm/target

The dependencies and versions are checked with `maven-enforcer-plugin`, which is not bound to the build:

    mvn package org.apache.maven.plugins:maven-enforcer-plugin:3.5.0:enforce \
        -Denforcer.rules=banDuplicatePomDependencyVersions,dependencyConvergence,requireUpperBoundDeps,requirePluginVersions

Unit tests (JUnit 5) are in `src/test/java` of a module; `mvn package` runs them. They are added lazily: a change or a fix of a class brings the tests for it. There is no lint configuration. Upstream tests (`cnd/<module>/test`) have not been ported.

## Architecture

- There is one NetBeans module, `Nbm` (`io.github.nbplugins.cnd`). The `cnd/*` and `dlight/*` jars are its `Class-Path` extensions and have no module manifest; the list is in `Nbm/pom.xml`.
- `cnd/` holds the CND modules. Rough layering: `cnd.utils`, `cnd.lexer` at the bottom; then `cnd.api.*`, `cnd.toolchain`, `cnd` and `cnd.source`; then `cnd.makeproject`, the `*.ui` modules and `cnd.editor`; `cnd.discovery` (projects from existing sources), `cnd.callgraph`, debuggers, `cnd.lsp` and `cnd.meson` on top.
- `dlight/` holds upstream dlight sources that NetBeans releases do not provide. There are no hand-written API stubs: take a missing API from a NetBeans release or from the original code, do not imitate it.
- There is no remote support, so the only build host is the local one, provided by the dummy list in `cnd.api.remote` `ServerList`.

## Modules of the plugin

- To ship another module: add it to the dependencies of `Nbm/pom.xml` together with the NetBeans APIs it uses, merge its upstream `layer.xml` into `Nbm/src/main/resources/io/github/nbplugins/cnd/nbm/layer.xml` (relative `url=` become `nbres:/...`), and call its upstream `ModuleInstall` from an installer in `Nbm`.
- Only direct dependencies of `Nbm` reach `OpenIDE-Module-Module-Dependencies`. A missing one shows only at run time (`NoClassDefFoundError`), also for classes that compile through a transitive one.
- Annotation registrations in an extension jar (`META-INF/generated-layer.xml`, `META-INF/services`) are picked up by NetBeans. The compiler needs `<proc>full</proc>` (root POM); do not write `Bundle.java` by hand.
- APIs that NetBeans opens to listed friends only need an implementation dependency (`moduleDependencies` in `Nbm/pom.xml`). That works for modules with a fixed implementation version (`dlight.*`, `lsp.client`), not for those whose version is the IDE build hash (`terminal`, `terminal.nb`, `terminalemulator`, `options.editor`): never declare such a dependency on the latter. The plugin gets these modules through `FriendAccess`, which adds it to their friend lists by reflection from `CndInstaller.validate()`.
- Libraries that the IDE ships as OSGi bundles (`gson`) are dependencies on the bundle (`useOSGiDependencies`), not jars inside the NBM.
- A `cnd/*` jar is no module of its own: do not look files up by the name of a module jar. A jar that has to be run separately is found through the code source of one of its classes.
- Files that upstream ships next to a module (`release/`) go to `Nbm/src/main/release`; the executable bit is set by `CndInstaller.restored()`.

## Dependencies

- Every version number of a dependency or a Maven plugin is a property of the root POM. Properties are sorted by name.
- Every dependency, including the modules of this project, is declared in the root `dependencyManagement`. Module POMs name dependencies without a version. The only version a module POM holds is that of the project itself (its parent).
- In every list of dependencies, `dependencyManagement` included, the dependencies are split into groups separated by blank lines, in this order:
  1. standard (`java`/`javax`), if there are any;
  2. external;
  3. NetBeans;
  4. own modules.

  Each group is sorted by `groupId`, then `artifactId`.
- A module declares what its code uses directly, and no dependency is declared twice.
- NetBeans APIs come from the release named by `netbeans.version`.
- After a change of dependencies or versions run the enforcer (see Build).

## Code model

`cnd.lsp` runs `clangd` (found on the `PATH` unless configured) through the NetBeans `lsp.client`, and writes `compile_commands.json` into the project directory, replacing an existing one. Semantic highlighting takes its colours from the `mod-<clangd token type>[-declaration]` categories. One `clangd` serves all projects; `lsp.client` starts it through `LanguageServerImpl`, holding the lock `LSPBindings.class`, so `io.github.nbplugins.cnd.lsp.server.ClangdProcess` takes its own lock only after that one, and a restart leaves the start to the client. The client reads the open documents while it holds its lock, and a change of a document calls the client: whoever calls `ensureServerRunning` locks the documents (`Document.render`) first, as a restart does on the event thread. `Process.destroy()` closes the stream of the answers too, so the client gets a `DrainingProcess`, which only closes the input of `clangd`.

Colours (`cnd.editor` `resources/cplusplus`): the standard profiles repeat the released CND (`Netbeans-CC-fontsColors.xml`, and `*-CC-semanticColors.xml` taken from the removed `cnd.modelutil`); the "C/C++ Modern" profile (`Modern-CC-fontsColors.xml`) has the colours of the `cnd` branch. A new category in any of the former needs an entry in the latter, possibly an empty one: a profile takes what it lacks from the `NetBeans` profile. `lsp.client` caches semantic colours, so a profile change shows fully only after an IDE restart.

`cnd.callgraph` is the upstream window with a new model, `io.github.nbplugins.cnd.callgraph.lsp`, which asks clangd (`callHierarchy`) through `LSPBindings` of `lsp.client`; this needs an implementation dependency on the latter.

For existing sources `cnd.discovery` takes include directories, macros and language standards from `compile_commands.json` of the build or from the compiler lines of the build log, and stores them in the project configuration. Upstream's discovery from DWARF and the parser is not ported, so there are no projects from binary files.

The sample projects are the directories of `cnd/cnd.makeproject/src/main/samples`, zipped by the build.

The `cnd.highlight` and `cnd.modelutil` sources are in the history of the original code before commit `d84e125315`.

## Naming

- New classes go to `io.github.nbplugins.cnd.<module code>` plus a functional subpackage. The code is the directory name without `cnd.` (`cnd.debugger.gdb2` → `...cnd.debugger.gdb2`, `Nbm` → `...cnd.nbm`, the module `cnd` → `...cnd.core`).
- Upstream classes without substantial changes stay in `org.netbeans.*`. A substantially changed class moves to the new package and names the original in its comment: `Based on {@code org.netbeans.modules.cnd.<...>.Foo} (apache/netbeans, branch cnd).` Update references in `layer.xml`, manifests and `META-INF/services`. Build-only edits (imports, annotations, replaced API calls) are not substantial.
- The Maven coordinates of a module are `io.github.nbplugins:netbeans-plugin-cnd-<code>`, with hyphens for the dots of the code (`netbeans-plugin-cnd-api-remote`, `netbeans-plugin-cnd-dlight-remote` for `dlight.remote`); its `<name>` starts with `NetBeans Plugin C/C++ `.
- Tests mirror the tested classes: a test is in the package of its class and is named after it (`a.b.Foo` → `a.b.FooTest`).

## Copyright headers

Modified or repackaged upstream files keep the ASF header and get `Modifications Copyright <year> nbplugins contributors` after it; new files get the nbplugins Apache 2.0 header; unmodified upstream files stay untouched. For Java files the pre-commit hooks (`pre-commit install`, also run by CI) do this: `build-scripts/update-copyright.py` adds the missing headers to the files changed since `main`, and [copyright-hook](https://github.com/nanoufo/copyright-hook) keeps the years at those of the last change (`2026-2027`). Other file types are edited by hand.

## Changelog, commits and releases

`CHANGELOG.md`: during development add bullets at the very top, newest first, without a heading. Each starts with a past-tense verb, describes the change as the user sees it and is committed together with that change. Every user-visible change needs one, changes of the user documentation and of the publication in Maven Central included; refactorings, other CI changes and fixes of unreleased features do not. A later change of an unreleased feature updates its bullet. A bullet is one short sentence: it is also a commit subject. Details go to the commit body.

Releases are published on GitHub and in Maven Central (only the NBM, as `io.github.nbplugins:netbeans-plugin-cnd-nbm`), from [nbplugins/NetbeansPluginCnd](https://github.com/nbplugins/NetbeansPluginCnd) (`.github/workflows/build.yml`, `build-scripts/autotag.sh`); the scheme is that of [NetbeansPluginKotlin](https://github.com/nbplugins/NetbeansPluginKotlin).

CI computes the version from git tags: the base tag `MAJOR.MINOR` plus the commit count, or the last release tag `MAJOR.MINOR.N` plus the commits after it. The POMs hold `MAJOR.MINOR.PATCH-SNAPSHOT`, of which CI reads only `MAJOR.MINOR`. A release starts with patch `0`. To build a package with a new version, raise the patch number to what CI would give the next commit, keep `-SNAPSHOT` and leave the POMs at that version. CI does not commit the version of a release. Change the version only with Maven, never by hand:

    mvn versions:set -DnewVersion=0.2.0-SNAPSHOT -DgenerateBackupPoms=false

- Starting a release is only that bump: CI creates the base tag.
- Finishing a release is only adding the heading `# MAJOR.MINOR` or `# MAJOR.MINOR (YYYY-MM-DD)`, matching the POM, as the first line of `CHANGELOG.md`; commit it as "Requested release MAJOR.MINOR". CI then tags, publishes a GitHub release and renames the heading to `MAJOR.MINOR.N`.

CI creates tags and releases only in `nbplugins/NetbeansPluginCnd`, on a push to (or a manual run on) `main` or `release/*`: a release is requested by merging the heading there. Pull requests and forks only build the NBM.

- The release notes are the bullets under the new heading, up to the next one. Without a date the heading gets that of the release.
- CI commits "Released MAJOR.MINOR.N" to the branch it releases from: pull it before further work.
- The `central` job runs `mvn deploy -P release -pl Nbm` after the GitHub release, with the repository secrets `CENTRAL_TOKEN_USERNAME`, `CENTRAL_TOKEN_PASSWORD`, `MAVEN_GPG_KEY` and `MAVEN_GPG_PASSPHRASE`. To publish again, re-run only the failed jobs (not all jobs: `calc_ver` then fails), or run the workflow manually on the release tag. The job waits up to 30 minutes for the publication; before a re-run check the deployment at central.sonatype.com, as a version which is still being published must not be uploaded again. The published POM has no parent and no dependencies. Locally `-P release` signs from the `verify` phase on: use `package`, or `-Dgpg.skip`.
- If publishing on GitHub fails, the next run on that branch removes the draft release and its tag. The heading is already renamed by then, so request the release again.

## Commit messages and pull requests

Pull requests are merged only by squash: the title and the description of a pull request become the message of the commit in `main` (GitHub adds `(#N)` to the subject).

- Commit subjects and pull request titles start with a past-tense verb.
- If a change adds a `CHANGELOG.md` bullet, the subject of the first commit of the branch is that bullet verbatim, without `- `. With several new bullets it is the main one, and the body repeats the others verbatim. Without a new bullet the subject describes the change.
- The body of the first commit says what was wrong or missing and what was changed, so that it is understandable without the pull request. It does not list files or repeat the diff.
- The title and the description of a pull request are the subject and the body of its first commit verbatim, not a "Summary/Test plan" template. Write them without hard wraps inside a paragraph.
- What was checked and what was not goes into a comment of the pull request, not into its description.
- The body of a commit, and so the description of a pull request, ends with a `Co-Authored-By` line for every model that took part, one line per model. It names the model and its version, not the tool: `Co-Authored-By: Claude Sonnet 5.6 <noreply@anthropic.com>`, not `Claude Code`. Nothing follows these lines, a "Generated with" line included. A later commit of another model adds its line to the description too.
- Later commits (review findings, fixes) have their own past-tense subjects. They are lost in the squash, so a change of the behaviour or of a bullet updates the title and the description before the merge.

## Workflow

A change goes through these steps in this order. Commit, push and the pull request are done only as far as the task asks for them (see Working rules).

1. Create a branch for the pull request from the up-to-date `main` of `nbplugins/NetbeansPluginCnd` (the `main` of a fork may be behind).
2. Make the change with its tests and `CHANGELOG.md` bullet, build, run the enforcer if dependencies changed, check in a running IDE, and commit.
3. Review cycle with Claude Opus 5.6 (a subagent that gets the diff against `main`): fix the findings, commit and review again, until there are none left to fix.
4. Push and open the pull request; put what was checked and what was not into a comment.
5. Codex review cycle: request a review with a comment `@codex review`. After pushing fixes reply to the findings, resolve their threads and request a new review, until there are no new findings.

## Working rules

- Commit, push and open a pull request only when asked, each of them separately: a request to commit is not a request to push.
- The repository is public: no paths of a developer's machine, host names or other references to local resources in files or commit messages.
- IDE files (`.classpath`, `.factorypath`, `.project`, `.settings/`) and generated files (such as an effective POM) are not committed.
- No submodules. A module that is in the repository is a part of the build and of the plugin; remove one that nothing needs together with its sources.
- Check a user-visible change in a running IDE before reporting it as done, and say what was not checked. Do not try the plugin in the IDE the developer works in: use a test machine or at least a separate `--userdir`, and stop only the IDE you started.

## Pitfalls

- Sources are in `src/main/java`, everything else except `.form` files in `src/main/resources`.
- A `#key` in an annotation must not come from a hand-written `Bundle.properties` in a package that also has `@Messages`: the build then depends on the classpath order. Declare the key in `@Messages`.
- Compiling does not show that a module works inside the IDE: missing friend access, resources or release files appear only at run time. Check in an IDE with a fresh `--userdir` and without system `cnd`, `cndext` and `dlight` clusters. On a display without a window manager click into the editor: `lsp.client` opens a document in the language server only on a focus event.
