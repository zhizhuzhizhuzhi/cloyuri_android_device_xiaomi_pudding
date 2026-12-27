#!/usr/bin/env -S PYTHONPATH=../../../tools/extract-utils python3
#
# SPDX-FileCopyrightText: 2024 The LineageOS Project
# SPDX-License-Identifier: Apache-2.0
#

import extract_utils.tools
from extract_utils.file import FileArgs
from extract_utils.makefiles import (
    write_mk_firmware,
    write_mk_firmware_ab_partitions,
    write_mk_guard_begin,
    write_mk_guard_end,
)
from extract_utils.module import FirmwareProprietaryFile
from extract_utils.fixups_blob import (
    blob_fixup,
    blob_fixups_user_type,
)
from extract_utils.fixups_lib import (
    lib_fixups,
    lib_fixups_user_type,
)
from extract_utils.main import (
    ExtractUtils,
    ExtractUtilsModule,
)

import importlib.util
from pathlib import Path

_pudding_spec = importlib.util.spec_from_file_location(
    "pudding_blob_fixups", Path(__file__).with_name("pudding_blob_fixups.py"))
_pudding_fixups = importlib.util.module_from_spec(_pudding_spec)
_pudding_spec.loader.exec_module(_pudding_fixups)

namespace_imports = [
    'device/xiaomi/pudding/compat',
    'device/xiaomi/sm8850-common',
    'hardware/qcom-caf/sm8850',
    'hardware/xiaomi',
    'vendor/xiaomi/sm8850-common',
]

lib_fixups: lib_fixups_user_type = {
    **lib_fixups,
}

blob_fixups: blob_fixups_user_type = {
    (
        'odm/etc/camera/snsc_bokeh_motiontuning.xml',
        'odm/etc/camera/snsc_enhance_motiontuning.xml',
        'odm/etc/camera/snsc_noface_motiontuning.xml',
        'odm/etc/camera/snsc_motiontuning.xml'
    ): blob_fixup()
        .regex_replace('xml=version', 'xml version'),
    (
        'vendor/lib64/libcameraopt.so',
    ): blob_fixup()
        .add_needed('libprocessgroup_shim.so'),
    (
        'odm/lib64/libMiEmojiEffect.so',
        'odm/lib64/libMiVideoFilter.so',
        'odm/lib64/libAncHumanPreviewBokeh.so',
        'odm/lib64/libarcsoft_beautyshot.so',
        'odm/lib64/libwa_widelens_undistort.so',
        'vendor/lib64/libMiPhotoFilter.so'
    ): blob_fixup()
        .clear_symbol_version('AHardwareBuffer_allocate')
        .clear_symbol_version('AHardwareBuffer_describe')
        .clear_symbol_version('AHardwareBuffer_lockPlanes')
        .clear_symbol_version('AHardwareBuffer_release')
        .clear_symbol_version('AHardwareBuffer_unlock')
        .clear_symbol_version('AHardwareBuffer_lock')
        .clear_symbol_version('AHardwareBuffer_isSupported'),
    (
       'odm/lib64/camera/components/com.qti.node.dewarp.so',
       'odm/lib64/hw/com.qti.chi.override.so',
       'odm/lib64/libcamximageformatutils.so',
       'odm/lib64/libchifeature2.so',
       'odm/lib64/vendor.qti.hardware.camera.offlinecamera-service-impl.so',
    ): blob_fixup()
        .replace_needed(
            'android.hardware.graphics.allocator-V1-ndk.so',
            'android.hardware.graphics.allocator-V2-ndk.so'
        ),
    (
       'vendor/lib64/vendor.xiaomi.hardware.camera.injection-V1-ndk.so',
       'vendor/lib64/vendor.xiaomi.hardware.camera.injection-client.so',
       'vendor/lib64/vendor.xiaomi.hardware.camera.injection-service.so',
    ): blob_fixup()
        .replace_needed(
            'android.hardware.camera.device-V1-ndk.so',
            'android.hardware.camera.device-V2-ndk.so'
        ),
    (
        'odm/lib64/camera/plugins/com.xiaomi.plugin.losslessjpeg.so'
    ): blob_fixup()
        .replace_needed(
            'libdng_sdk.so',
            'libdng_sdk-pudding.so'
        ),
    (
        "odm/lib64/camera/dynamicplugins/com.xiaomi.plugin.mialgoallinone.so",
        "odm/lib64/camera/plugins/com.xiaomi.plugin.anchor.so",
        "odm/lib64/camera/preloadplugins/com.xiaomi.plugin.asd.so",
        "odm/lib64/camera/preloadplugins/com.xiaomi.plugin.offcamb2y.so",
        "odm/lib64/camera/preloadplugins/com.xiaomi.plugin.offcamformatconvertor.so",
        "odm/lib64/camera/preloadplugins/com.xiaomi.plugin.offcamheic.so",
        "odm/lib64/camera/preloadplugins/com.xiaomi.plugin.offcamjpeg.so",
        "odm/lib64/camera/preloadplugins/com.xiaomi.plugin.offcammfnr.so",
        "odm/lib64/camera/preloadplugins/com.xiaomi.plugin.offcammlawb.so",
        "odm/lib64/camera/preloadplugins/com.xiaomi.plugin.offcamyuveis.so",
        "odm/lib64/camera/preloadplugins/com.xiaomi.plugin.offcamyuvreprocess.so",
        "odm/lib64/camera/preloadplugins/com.xiaomi.plugin.offcamyuvsplit.so",
        "odm/lib64/camera/preloadplugins/com.xiaomi.plugin.offlineawbideal.so",
        "odm/lib64/camera/preloadplugins/com.xiaomi.plugin.offlineb2y.so",
        "odm/lib64/camera/preloadplugins/com.xiaomi.plugin.offlineehdr.so",
        "odm/lib64/camera/preloadplugins/com.xiaomi.plugin.offlineformatconvertor.so",
        "odm/lib64/camera/preloadplugins/com.xiaomi.plugin.offlinehdrraw2y.so",
        "odm/lib64/camera/preloadplugins/com.xiaomi.plugin.offlineheic.so",
        "odm/lib64/camera/preloadplugins/com.xiaomi.plugin.offlinei2y.so",
        "odm/lib64/camera/preloadplugins/com.xiaomi.plugin.offlinejpeg.so",
        "odm/lib64/camera/preloadplugins/com.xiaomi.plugin.offlinemfnr.so",
        "odm/lib64/camera/preloadplugins/com.xiaomi.plugin.offlinemlawb.so",
        "odm/lib64/camera/preloadplugins/com.xiaomi.plugin.offlinetintless.so",
        "odm/lib64/camera/preloadplugins/com.xiaomi.plugin.offlinetintlesshdr.so",
        "odm/lib64/camera/preloadplugins/com.xiaomi.plugin.offlineyuveis.so",
        "odm/lib64/camera/preloadplugins/com.xiaomi.plugin.offlineyuvreprocess.so",
        "odm/lib64/camera/preloadplugins/com.xiaomi.plugin.offlineyuvsplit.so",
        "odm/lib64/camera/preloadplugins/com.xiaomi.plugin.offlineyuvwarp.so",
        "odm/lib64/com.xiaomi.plugin.ecdengine.so",
        "vendor/bin/hw/vendor.qti.camera.provider-service_64",
        "vendor/lib64/camera/components/com.mi.node.fd.so",
        "vendor/lib64/camera/components/com.qti.node.fd.so",
        "vendor/lib64/com.xiaomi.stubv1.camx.so",
        "vendor/lib64/hw/camera.qcom.core.so",
        "vendor/lib64/libcamxdumpinforecorder.so",
        "vendor/lib64/libmicamera_hal_core.so",
        "vendor/lib64/libsimulation.so",
    ): blob_fixup()
        .replace_needed(
            'libtinyxml2.so',
            'libtinyxml2-v36.so'
        ),
    'vendor/etc/perf/targetresourceconfigs.xml': blob_fixup().call(
        _pudding_fixups.fixup_storage),
    'vendor/bin/vppservice': blob_fixup()
        .add_needed('libpudding_vpp_legacy_route.so'),
    'odm/bin/hw/vendor.xiaomi.sensor.citsensorservice.aidl': blob_fixup().call(
        _pudding_fixups.fixup, 'odm/bin/hw/vendor.xiaomi.sensor.citsensorservice.aidl'),
    'vendor/bin/init.kernel.post_boot-canoe_default_6_2.sh': blob_fixup().call(
        _pudding_fixups.fixup, 'vendor/bin/init.kernel.post_boot-canoe_default_6_2.sh'),
    'vendor/etc/perf/perfboostselection.xml': blob_fixup().call(
        _pudding_fixups.fixup, 'vendor/etc/perf/perfboostselection.xml'),
    'vendor/etc/perf/qapeboostsconfig.xml': blob_fixup().call(
        _pudding_fixups.fixup, 'vendor/etc/perf/qapeboostsconfig.xml'),
}  # fmt: skip


class BoardFirmware(FirmwareProprietaryFile):
    """Keep extract-only images out of radio packaging and A/B declarations."""

    def write_makefiles(self, module, ctx):
        files = [f for f in self.file_list.all_files if FileArgs.EXTRACT_ONLY not in f.args]
        write_mk_firmware_ab_partitions(files, ctx.board_config_mk_out)
        write_mk_guard_begin('TARGET_DEVICE', module.device, ctx.mk_out)
        ctx.mk_out.write("""
# Legacy Make trees may lack the checked radio helper.
ifndef add-radio-file-sha1-checked
define add-radio-file-sha1-checked
$(if $(filter $(2),$(word 1,$(shell sha1sum $(LOCAL_PATH)/$(1)))),$(call add-radio-file,$(1)),$(error Radio SHA-1 mismatch: $(LOCAL_PATH)/$(1)))
endef
endif
""")
        write_mk_firmware(module.vendor_path, self.vendor_rel_sub_path, files, ctx.mk_out)
        write_mk_guard_end(ctx.mk_out)


def write_camera_inputs(ctx, packages_ctx):
    # The lifetime adapter is maintained in a separate Blueprint package.
    # Its input order is checked by the existing camera tool.
    ctx.bp_out.write("""
filegroup {
    name: "pudding_camera_engine_inputs",
    srcs: [
        "proprietary/vendor/lib64/libmialgoengine.so",
        "proprietary/vendor/lib64/libcameraopt.so",
        "proprietary/vendor/lib64/libcameraopt_stub.so",
    ],
    visibility: ["//vendor/xiaomi/pudding/preview-lifetime:__pkg__"],
}
""")
    ctx.product_mk_out.write('\nPRODUCT_PACKAGES += libmialgoengine libpudding_camfix\n')


module = ExtractUtilsModule(
    'pudding',
    'xiaomi',
    blob_fixups=blob_fixups,
    lib_fixups=lib_fixups,
    namespace_imports=namespace_imports,
    check_elf=True,
    skip_main_proprietary_file=True,
)
module.proprietary_files.append(BoardFirmware(module.proprietary_file_path('proprietary-firmware.txt')))
module.add_proprietary_file(
    'proprietary-files.txt',
    post_makefile_generation_fn=write_camera_inputs,
)


def common_module():
    # get_module loads a fresh instance for this extraction. Never register
    # board-specific callbacks in the SM8850 module or mutate global rules.
    common = ExtractUtils.get_module('sm8850-common', module.vendor)
    for path in ('odm/lib64/libmiface.so', 'vendor/bin/hw/android.hardware.powerstats-service.qti'):
        if path in common.blob_fixups:
            raise ValueError(f"Review the shared fixup before pinning {path}")
        common.blob_fixups[path] = blob_fixup().call(_pudding_fixups.fixup, path)
    return common


if __name__ == '__main__':
    ExtractUtils(module, [common_module()]).run()
