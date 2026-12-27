# Xiaomi 17 (pudding)

Use the Cloyuri Android 17 manifest with its pudding group. The common
SM8850 scheduling and graphics policy is in `device/cloyuri/sm8850-common`.
Xiaomi HALs and platform configuration live in `device/xiaomi/sm8850-common`.
Keep panel calibration, NFC, firmware and the boot image layout here.

## External dependencies

Supply the files listed in `dependencies.lock.json` from an authorized source.
These include the matched OS4 kernel and DLKM bundle in
`device/xiaomi/pudding-kernel-os4`, proprietary Xiaomi and QTI inputs, the
device camera APK and the stock brightness policy. The camera module consumes
a complete APK. Soong signs it during the build. Do not combine kernel modules
from different releases or place signing keys in this repository.

## Board adapters and extraction

Run this board's extraction entry point with the matching OS4 inputs.
The three reviewed ELF files in pudding-blob-rules.json are accepted
only at their recorded SHA-256 values. The two shared HAL checks run
only during board extraction. The platform extraction entry point can
run on its own. The board owns the CIT client, VPP service, performance
resources, post-boot settings and the MiSys services.

Keep the panel rules, CWB refresh and VPP library in compat/. The product
selects them at build time. The hardware HALs do not need to read the
product name. Verify the dependency lock after regenerating vendor files.

## Audio on the OS4 kernel

The 6.12 kernel and its DSP firmware use the matching OS4 audio binaries.
The product exports the audio namespace in this directory. The SM8850
extraction hook exposes the original inputs through filegroups. It leaves
the CAF implementations available to other products. Use the audio core
and effects AIDL v3 declarations with this HAL. Keep the framework
extension library with the enabled system_ext property. The current
audioserver registers the extension in its own process.

Before flashing, check the vendor image against the locked input hashes,
the init service and socket permissions, and the AIDL versions. On a
device, check boot completion, AGM, PAL, the core and effects services
and the audio extension, then test playback and capture separately.

## Verify and build

Run from the Android source root with Python 3.11 or newer. The second
command checks that each board input belongs to a manifest project or
to the external input lock. It runs the pinned extract-utils twice in a
temporary directory, first without the product directory, then with the
product. Regenerated files must match the checked-in vendor files.

```sh
python3 device/xiaomi/pudding/tools/verify-dependencies.py
python3 device/xiaomi/pudding/tools/verify-source-layout.py --generated
bash build-cloyuri.sh --lunch cloyuri_pudding_gapps-cp2a-userdebug -- fastbootpackage
```

For the base product use `cloyuri_pudding-cp2a-userdebug`. The GApps target
also needs the separately supplied Google packages. The archive and SHA-256
file are in the selected output tree under `target/product/pudding/`.
Development builds use Android test keys. For release builds use the exact
target-files archive and an external signing configuration with
`vendor/cloyuri/build/tools/release-fastboot.py`.
