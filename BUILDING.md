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

## Verify and build

Run from the Android source root with Python 3.11 or newer.

```sh
python3 device/xiaomi/pudding/tools/verify-dependencies.py
bash build-cloyuri.sh --lunch cloyuri_pudding_gapps-cp2a-userdebug -- fastbootpackage
```

For the base product use `cloyuri_pudding-cp2a-userdebug`. The GApps target
also needs the separately supplied Google packages. The archive and SHA-256
file are in the selected output tree under `target/product/pudding/`.
Development builds use Android test keys. For release builds use the exact
target-files archive and an external signing configuration with
`vendor/cloyuri/build/tools/release-fastboot.py`.
