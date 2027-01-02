# C/C++ plugin for Apache NetBeans

![Build](https://github.com/nbplugins/NetbeansPluginCnd/actions/workflows/build.yml/badge.svg)
[![Release](https://img.shields.io/github/v/release/nbplugins/NetbeansPluginCnd)](https://github.com/nbplugins/NetbeansPluginCnd/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/nbplugins/NetbeansPluginCnd/total)](https://github.com/nbplugins/NetbeansPluginCnd/releases)

C/C++ support for current Apache NetBeans releases: a port of the CND modules from the [`cnd` branch of apache/netbeans](https://github.com/apache/netbeans/tree/cnd). The port is incomplete.

## History

The C/C++ support (CND) was developed for NetBeans IDE and Sun Studio by Sun Microsystems, and later by Oracle. After NetBeans moved to the Apache Software Foundation, its code was donated too, but it never became a part of the Apache NetBeans releases: it stayed in the [`cnd` branch](https://github.com/apache/netbeans/tree/cnd).

In 2026 development resumed as a plugin for current NetBeans releases at <https://github.com/nbplugins/NetbeansPluginCnd>.

## Features

- C, C++ and Fortran files with syntax highlighting, code folding and formatting settings.
- Makefile projects, including those created by earlier NetBeans versions.
- Meson projects.
- New C/C++ applications and libraries, with generated makefiles.
- Sample projects.
- Projects from existing sources (CMake, `configure` or your own makefile); include directories and macros for code assistance are taken from the build.
- Building from the IDE and debugging with gdb.
- Code completion, error marks, navigation, semantic highlighting, finding usages and renaming through [clangd](https://clangd.llvm.org/).
- Call graph of functions; the functions called by a function need clangd 20 or newer.

Not supported: creating a project from a binary file.

Remote development is not supported.

## Requirements

- Apache NetBeans 29 on Java 17 or newer. The plugin has been tried on Linux only.
- A compiler, `make` and `gdb` for building and debugging.
- `meson` for Meson projects.

The plugin cannot parse code by itself, so it requires [clangd](https://clangd.llvm.org/) for code assistance: completion, error marks, navigation, semantic highlighting, finding usages, renaming and the call graph. The plugin finds `clangd` on the `PATH`. If it is not there, set the path to the executable (on Windows usually `C:\Program Files\LLVM\bin\clangd.exe`) in **Tools → Options → C/C++ → LSP Server**. If `clangd` is not found, cannot be started or stops at once, the plugin shows a notification which opens these settings. The plugin writes `compile_commands.json` to the project directory, replacing an existing one.

To install `clangd`:

| System | How to install |
|---|---|
| Fedora | `sudo dnf install clang-tools-extra` |
| Debian, Ubuntu | `sudo apt install clangd` |
| Arch Linux | `sudo pacman -S clang` |
| openSUSE | `sudo zypper install clang-tools` |
| macOS | `brew install llvm`; `clangd` is then in `$(brew --prefix llvm)/bin`, which is not on the `PATH` |
| Windows | `winget install LLVM.LLVM` |

For other systems see the [clangd installation guide](https://clangd.llvm.org/installation). The plugin itself has been tried on Linux only.

## Installation

Download the `.nbm` file from the [releases](https://github.com/nbplugins/NetbeansPluginCnd/releases), then choose **Tools → Plugins → Downloaded → Add Plugins** in NetBeans.

The plugin conflicts with the C/C++ modules of old NetBeans releases (the `cnd`, `cndext` and `dlight` clusters): disable them if your installation has them.

## Building

    mvn package

The plugin is built to `Nbm/target`.

## Changes and license

See [CHANGELOG.md](CHANGELOG.md). Licensed under the [Apache License 2.0](LICENSE); see [NOTICE](NOTICE).

The adaptation to current NetBeans releases was done with the AI model **Claude Sonnet 5.6**.
