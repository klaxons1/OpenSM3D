# Symbian performance MIDlet

- **Install:** [OpenSM3D-symbian-perf.jar](OpenSM3D-symbian-perf.jar), with [its JAD](OpenSM3D-symbian-perf.jad) if required.
- **Version:** 1.2.5; CLDC 1.1, MIDP 2.0, M3G/JSR-184, MMAPI/JSR-135.
- **Status:** compiled, CLDC-preverified, logic-tested; not phone- or emulator-tested.
- **Details:** [fixes, tests, rebuild steps, and limits](../docs/symbian-build.md).
- **Provenance:** [build-info.json](build-info.json).
- **Integrity:** run `sha256sum -c SHA256SUMS` from this directory.

No native M3G or GLES DLLs are included. This MIDlet uses the phone's graphics stack.
