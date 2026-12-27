#
# Copyright (C) 2023 The Android Open Source Project
#
# SPDX-License-Identifier: Apache-2.0
#

# This panel needs its own backlight nodes. BoostFramework submits the launch
# hint with the process ID on this board, so Power HAL must not send it twice.
$(call soong_config_set,xiaomi_ueventd,board_config,//device/xiaomi/pudding/compat:pudding_ueventd_config)
$(call soong_config_set_bool,xiaomi_power,framework_launch_hint,true)

# Inherit from sm8850-common
$(call inherit-product, device/xiaomi/sm8850-common/common.mk)
PRODUCT_CHARACTERISTICS := nosdcard

PRODUCT_COPY_FILES += \
    device/xiaomi/pudding/compat/usb_compositions.conf:$(TARGET_COPY_OUT_ODM)/etc/usb_compositions.conf \
    device/xiaomi/pudding/compat/usb-peripherals.rc:$(TARGET_COPY_OUT_VENDOR)/etc/init/init.pudding.usb-peripherals.rc

PRODUCT_SOONG_NAMESPACES += device/xiaomi/pudding/compat
PRODUCT_PACKAGES += \
    init.xiaomi.legacy-qos.rc \
    vendor_etc_hal_uuid_map_pudding_xml

# Keep the OS4 audio graph, clients, devices and processing modules together.
# Only this product exports the matching prebuilt namespace.
PRODUCT_SOONG_NAMESPACES += device/xiaomi/pudding/audio

# Runtime dependencies of the frozen audio clients. The other v3 audio
# interfaces are already selected by sm8850-common.
PRODUCT_PACKAGES += \
    android.hardware.audio.effect-V3-ndk.vendor \
    android.hardware.bluetooth.audio-V5-ndk.vendor

# Get non-open-source specific aspects
$(call inherit-product, vendor/xiaomi/pudding/pudding-vendor.mk)

# Preserve this board's existing persistent-data client authorization.
PRODUCT_SYSTEM_PROPERTIES += ro.cloyuri.hardware.pdb_client=true

# Complete stock screen-light captures when display content is static.
PRODUCT_PACKAGES += libpudding_cwb_refresh

# Camera
PRODUCT_PACKAGES += \
    android.hardware.graphics.allocator-V1-ndk.vendor \
    vendor.qti.hardware.camera.offlinecamera-V2-ndk.vendor

# The edition selects the LPA. Keep this device's embedded-slot overlay.
# Overlays
PRODUCT_PACKAGES += \
    FrameworksResPudding \
    NfcOverlayPudding \
    PuddingEuiccOverlay \
    SettingsOverlayPudding \
    SettingsProviderOverlayPudding \
    SystemUIResPudding \
    WifiOverlayPudding

# Keep vendor dependencies private to their consumers. The platform
# resolves system-server JARs by bare name for R8 tracing and dexpreopt.
PRODUCT_SOONG_NAMESPACES += \
    $(LOCAL_PATH)/imsvt \
    $(LOCAL_PATH)/performance \
    $(LOCAL_PATH)/thales \
    $(LOCAL_PATH)/vibrator

# Compatibility for absolute ODM paths used by the stock camera stack.
$(call inherit-product, device/xiaomi/pudding/camera-odm-compat/packages.mk)

# Signed fingerprint TA matches the Global335 TZ while retaining CN318 radio firmware.
PRODUCT_COPY_FILES += \
    device/xiaomi/pudding/firmware-fingerprint/gfus_v1.b00:$(TARGET_COPY_OUT_ODM)/firmware/gfus_v1.b00 \
    device/xiaomi/pudding/firmware-fingerprint/gfus_v1.b01:$(TARGET_COPY_OUT_ODM)/firmware/gfus_v1.b01 \
    device/xiaomi/pudding/firmware-fingerprint/gfus_v1.b02:$(TARGET_COPY_OUT_ODM)/firmware/gfus_v1.b02 \
    device/xiaomi/pudding/firmware-fingerprint/gfus_v1.b03:$(TARGET_COPY_OUT_ODM)/firmware/gfus_v1.b03 \
    device/xiaomi/pudding/firmware-fingerprint/gfus_v1.b04:$(TARGET_COPY_OUT_ODM)/firmware/gfus_v1.b04 \
    device/xiaomi/pudding/firmware-fingerprint/gfus_v1.b05:$(TARGET_COPY_OUT_ODM)/firmware/gfus_v1.b05 \
    device/xiaomi/pudding/firmware-fingerprint/gfus_v1.b06:$(TARGET_COPY_OUT_ODM)/firmware/gfus_v1.b06 \
    device/xiaomi/pudding/firmware-fingerprint/gfus_v1.b07:$(TARGET_COPY_OUT_ODM)/firmware/gfus_v1.b07 \
    device/xiaomi/pudding/firmware-fingerprint/gfus_v1.b08:$(TARGET_COPY_OUT_ODM)/firmware/gfus_v1.b08 \
    device/xiaomi/pudding/firmware-fingerprint/gfus_v1.mdt:$(TARGET_COPY_OUT_ODM)/firmware/gfus_v1.mdt

# Peripheral services and device configuration
PRODUCT_PACKAGES += \
    MiuiCameraPudding \
    libcamera_algoup_jni.pudding \
    libcamera_mianode_jni.pudding \
    QPerformance \
    UxPerformance \
    QXPerformance

PRODUCT_COPY_FILES += \
    device/xiaomi/pudding/nfc/etc/libnfc-nci.conf:$(TARGET_COPY_OUT_ODM)/etc/libnfc-nci.conf \
    device/xiaomi/pudding/nfc/etc/st54l_conf.txt:$(TARGET_COPY_OUT_ODM)/etc/st54l_conf.txt \
    device/xiaomi/pudding/nfc/firmware/st54l_fw.bin:$(TARGET_COPY_OUT_ODM)/firmware/st54l_fw.bin \
    device/xiaomi/pudding/camera/miuicamera-hiddenapi-package-whitelist.xml:$(TARGET_COPY_OUT_SYSTEM)/etc/sysconfig/miuicamera-hiddenapi-package-whitelist.xml \
    device/xiaomi/pudding/rootdir/init.pudding-postboot.rc:$(TARGET_COPY_OUT_VENDOR)/etc/init/init.pudding-postboot.rc

PRODUCT_VENDOR_PROPERTIES += \
    ro.vendor.nfc.default.conf=st54l_conf.txt \
    ro.vendor.nfc.customRF=1 \
    ro.vendor.nfc.RF.conf.items=8

# ST HAL requires its separate firmware and RF path configuration.
PRODUCT_COPY_FILES += device/xiaomi/pudding/nfc/etc/libnfc-hal-st.conf:$(TARGET_COPY_OUT_ODM)/etc/libnfc-hal-st.conf
# Java boost wrappers also require their JNI implementation and broker.
PRODUCT_PACKAGES += libqti_performance libbeluga perfservice
PRODUCT_COPY_FILES += \
    vendor/qcom/sm8850/system/perf/proprietary/system/etc/permissions/com.qualcomm.qti.Performance.xml:$(TARGET_COPY_OUT_SYSTEM)/etc/permissions/com.qualcomm.qti.Performance.xml \
    vendor/qcom/sm8850/system/perf/proprietary/system/etc/permissions/com.qualcomm.qti.UxPerformance.xml:$(TARGET_COPY_OUT_SYSTEM)/etc/permissions/com.qualcomm.qti.UxPerformance.xml

$(call inherit-product, device/xiaomi/pudding/vibrator/vibrator.mk)

$(call inherit-product, device/xiaomi/pudding/thales/thales.mk)

# BoostFramework now uses Class.forName; Zygote preloads the matching JNI.
PRODUCT_BOOT_JARS += QPerformance UxPerformance

# Original HyperOS dual ALS policy, loaded only on pudding.
PRODUCT_PACKAGES += PuddingStockBrightness PuddingBrightnessFrameworkResources \
    PuddingBrightnessDeviceResources
PRODUCT_PACKAGES += pudding-hardware-adapters
PRODUCT_SYSTEM_SERVER_JARS += pudding-hardware-adapters
PRODUCT_SYSTEM_PROPERTIES += \
    ro.cloyuri.hardware.class=com.xiaomi.pudding.brightness.stock.PuddingHardware \
    ro.cloyuri.compat.light_fusion=true \
    ro.cloyuri.compat.linear_brightness=true

# The classifier requires the model and the private JNI stack in performance/.
PRODUCT_PACKAGES += workloadclassifier
PRODUCT_COPY_FILES += vendor/qcom/sm8850/system/perf/proprietary/system_ext/etc/perf/wlc_model.tflite:$(TARGET_COPY_OUT_SYSTEM_EXT)/etc/perf/wlc_model.tflite

PRODUCT_COPY_FILES += vendor/qcom/sm8850/system/perf/proprietary/system_ext/etc/perf/scaler_params.pb:$(TARGET_COPY_OUT_SYSTEM_EXT)/etc/perf/scaler_params.pb

# Exact pudding panel identity from stock335 odm/etc/build.prop.
PRODUCT_ODM_PROPERTIES += \
    vendor.display.demura_primary_panel_override_low=175 \
    vendor.display.demura_primary_panel_override_high=8448

# Stock pudding disables the legacy fb0 whitepoint calibration interface.
PRODUCT_ODM_PROPERTIES += ro.vendor.whitepoint_calibration_enable=false

# Export this SoC's performance modules to Make.
PRODUCT_SOONG_NAMESPACES += vendor/qcom/sm8850/system/perf

PRODUCT_COPY_FILES += device/xiaomi/pudding/camera/firmware/pudding_ofilm_s5kjn5_bu24619_tele_ii_ois.coeff:$(TARGET_COPY_OUT_ODM)/firmware/pudding_ofilm_s5kjn5_bu24619_tele_ii_ois.coeff
PRODUCT_COPY_FILES += device/xiaomi/pudding/camera/firmware/pudding_ofilm_s5kjn5_bu24619_tele_ii_ois.mem:$(TARGET_COPY_OUT_ODM)/firmware/pudding_ofilm_s5kjn5_bu24619_tele_ii_ois.mem
PRODUCT_COPY_FILES += device/xiaomi/pudding/camera/firmware/pudding_ofilm_s5kjn5_bu24619_tele_ii_ois.pher:$(TARGET_COPY_OUT_ODM)/firmware/pudding_ofilm_s5kjn5_bu24619_tele_ii_ois.pher
PRODUCT_COPY_FILES += device/xiaomi/pudding/camera/firmware/pudding_ofilm_s5kjn5_bu24619_tele_ii_ois.prog:$(TARGET_COPY_OUT_ODM)/firmware/pudding_ofilm_s5kjn5_bu24619_tele_ii_ois.prog
PRODUCT_COPY_FILES += device/xiaomi/pudding/camera/firmware/pudding_sunny_s5kjn5_bu24619_tele_i_ois.coeff:$(TARGET_COPY_OUT_ODM)/firmware/pudding_sunny_s5kjn5_bu24619_tele_i_ois.coeff
PRODUCT_COPY_FILES += device/xiaomi/pudding/camera/firmware/pudding_sunny_s5kjn5_bu24619_tele_i_ois.mem:$(TARGET_COPY_OUT_ODM)/firmware/pudding_sunny_s5kjn5_bu24619_tele_i_ois.mem
PRODUCT_COPY_FILES += device/xiaomi/pudding/camera/firmware/pudding_sunny_s5kjn5_bu24619_tele_i_ois.pher:$(TARGET_COPY_OUT_ODM)/firmware/pudding_sunny_s5kjn5_bu24619_tele_i_ois.pher
PRODUCT_COPY_FILES += device/xiaomi/pudding/camera/firmware/pudding_sunny_s5kjn5_bu24619_tele_i_ois.prog:$(TARGET_COPY_OUT_ODM)/firmware/pudding_sunny_s5kjn5_bu24619_tele_i_ois.prog

# Explicit privileged permissions requested by the platform-signed camera.
PRODUCT_COPY_FILES += device/xiaomi/pudding/camera/privapp-permissions-pudding-camera.xml:$(TARGET_COPY_OUT_SYSTEM)/etc/permissions/privapp-permissions-pudding-camera.xml

# Exact panel subpixel rendering configuration; physical text clarity verified.
PRODUCT_COPY_FILES += device/xiaomi/pudding/configs/display/spr_cfg_xiaomi_p3_42_02_0a_vhm_mode_dsc_dsi_panel.xml:$(TARGET_COPY_OUT_ODM)/etc/spr_cfg_xiaomi_p3_42_02_0a_vhm_mode_dsc_dsi_panel.xml

# Exact original HyperOS318 device identifiers from the pre-flash backup.
PRODUCT_BRAND_FOR_ATTESTATION := Xiaomi
PRODUCT_DEVICE_FOR_ATTESTATION := pudding
PRODUCT_MANUFACTURER_FOR_ATTESTATION := Xiaomi
# Original HyperOS bootimage/system_dlkm/vendor_dlkm identify this CN device as 25113PN0EC.
# All five property-attestation fields were isolated; only global EG model was rejected by KeyMint.
PRODUCT_MODEL_FOR_ATTESTATION := 25113PN0EC
PRODUCT_NAME_FOR_ATTESTATION := pudding

# VPP-only secure CDSP naming compatibility and matching factory DSP dependencies.
PRODUCT_PACKAGES += libpudding_vpp_legacy_route libsvswdsp libsvswdsp_skel

# Original MiSys implementation; camera persistence only, no HypSys diagnostics.
PRODUCT_PACKAGES += pudding-misys-service

PRODUCT_PACKAGES += pudding-misys-core-service

PRODUCT_COPY_FILES += device/xiaomi/pudding/rootdir/init.pudding.radio-control.rc:$(TARGET_COPY_OUT_SYSTEM_EXT)/etc/init/init.pudding.radio-control.rc

# The stock QTI meter requires QPT telemetry enabled after HAL startup.
PRODUCT_COPY_FILES += device/xiaomi/pudding/rootdir/init.pudding-powerstats.rc:$(TARGET_COPY_OUT_VENDOR)/etc/init/init.pudding-powerstats.rc

# Stock IMS VT is required even for voice calls carrying video ringback.
PRODUCT_PACKAGES += pudding-imsvtdaemon pudding-imsvt-aidl
PRODUCT_COPY_FILES += device/xiaomi/pudding/imsvt/etc/seccomp_policy/imsvtdaemon.policy:$(TARGET_COPY_OUT_SYSTEM_EXT)/etc/seccomp_policy/imsvtdaemon.policy

$(call inherit-product, device/xiaomi/pudding/sensors/fov/stock-fov.mk)

# IFAA application Binder frontend for the stock AIDL mlipay HAL.
PRODUCT_PACKAGES += IFAAService

# Use the Xiaomi camera with the original AOSPA camera icon.
TARGET_CAMERA_PACKAGE_NAME := com.android.camera

# Match stock SM8850 emsync mode enumeration; destination scaler blocks it.
PRODUCT_ODM_PROPERTIES += vendor.display.disable_dest_scaler=1

# The CameraManager in Cloyuri filters onboard IDs 2+ by exact package.
# The stock camera must see the SAT and physical IDs when it selects a session.
PRODUCT_VENDOR_PROPERTIES += vendor.camera.aux.packagelist=com.android.camera

# cameraserver uses this separate list for full-size JPEG/YUV streams.
# QTI declares a system-restricted property. Load it through init.
PRODUCT_SYSTEM_EXT_PROPERTIES += persist.vendor.camera.privapp.list=com.android.camera

# Permit native ARR low-rate idle selection on the LTPO panel.
PRODUCT_SYSTEM_PROPERTIES += debug.sf.vrr_idle_min_fps=1
