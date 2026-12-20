# MODAPK build

GitHub Actions builds Android shared libraries for the configured ABIs and converts
`ModMenu.java` into smali. Download the `mod-ready-to-copy` artifact from the
Actions run.

Outputs:
- `lib/arm64-v8a/libmod.so`
- `lib/armeabi-v7a/libmod.so`
- `smali/com/mod/ModMenu.smali`

Note: the Java native declarations in the supplied source do not have matching JNI
implementations in `main.cpp`; compilation does not establish runtime functionality.
