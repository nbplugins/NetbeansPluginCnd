# Unreleased

- Added C, C++ and Fortran file support: the files are recognized and opened with syntax highlighting and code folding.
- Added support for existing C/C++ makefile projects created by earlier NetBeans versions: they open again and show their folders and files.
- Added the gdb debugger for C/C++ projects.
- Added building of projects from the IDE.
- Added code completion, error marks, navigation and semantic highlighting in C/C++ projects through clangd, which has to be installed. The plugin writes `compile_commands.json` to the project directory.
- Added the C, C++ and header formatting settings to the Options dialog.
- Restored the C/C++ colours of the old plugin in the standard profiles and added the "C/C++ Modern" profile with the newer ones. Restart the IDE after switching the profile to update the semantic highlighting.
