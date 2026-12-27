#
# Copyright (C) 2024 The Android Open Source Project
#
# SPDX-License-Identifier: Apache-2.0
#

TARGET_BOARD_PLATFORM := canoe
include device/xiaomi/pudding/kernel.mk
TARGET_KERNEL_VERSION := 6.12
TARGET_PREBUILT_KERNEL := $(PUDDING_KERNEL_PATH)/kernel
TARGET_USES_KERNEL_PLATFORM := false
TARGET_KERNEL_DLKM_DISABLE := true
TARGET_PROVIDES_POWERHAL := true
TARGET_PROVIDES_STRONGBOX_WEAVER := true
TARGET_PROVIDES_VIBRATOR_SERVICE := true
# This product ships the factory Thales services in thales/. Avoid generating
# competing service and VINTF rules from either unused NXP implementation.
PRODUCT_SOURCE_ROOT_DIRS += \
    -hardware/nxp/keymint/generic \
    -hardware/nxp/weaver/generic \
    -vendor/nxp/opensource/keymaster
TARGET_BOOT_ANIMATION_RES := 1080
# Preserve CAF driver configuration without inheriting the older AOSPA QTI stack.
TARGET_USES_QCOM_CAF_MAKEFILES := true
PRODUCT_SOURCE_ROOT_DIRS += -hardware/xiaomi/aidl/touch

# Inherit from products. Most specific first.
$(call inherit-product, $(SRC_TARGET_DIR)/product/core_64_bit_only.mk)
$(call inherit-product, $(SRC_TARGET_DIR)/product/aosp_base_telephony.mk)

# Inherit from pudding device.
$(call inherit-product, device/xiaomi/pudding/device.mk)

$(call inherit-product, vendor/cloyuri/config/common.mk)

# Kernel and loadable modules
# BoardConfig.mk generates modules.load.recovery from the matched kernel list.
PUDDING_KERNEL_DIR := $(patsubst %/kernel,%,$(TARGET_PREBUILT_KERNEL))
PUDDING_MODULE_RELEASE := $(PUDDING_KERNEL_RELEASE)
PRODUCT_COPY_FILES += \
	$(PUDDING_KERNEL_DIR)/kernel:kernel
PRODUCT_COPY_FILES += \
    $(call find-copy-subdir-files,*,$(PUDDING_KERNEL_DIR)/vendor_dlkm/,$(TARGET_COPY_OUT_VENDOR_DLKM)/lib/modules) \
    $(filter-out %/modules.load.recovery,$(call find-copy-subdir-files,*,$(PUDDING_KERNEL_DIR)/vendor_ramdisk/,$(TARGET_COPY_OUT_VENDOR_RAMDISK)/lib/modules)) \
    $(call find-copy-subdir-files,*,$(PUDDING_KERNEL_DIR)/system_dlkm_flatten/,$(TARGET_COPY_OUT_SYSTEM_DLKM)/flatten/lib/modules) \
    $(call find-copy-subdir-files,*,$(PUDDING_KERNEL_DIR)/system_dlkm/,$(TARGET_COPY_OUT_SYSTEM_DLKM)/lib/modules/$(PUDDING_MODULE_RELEASE))

PRODUCT_DEVICE := pudding
PRODUCT_NAME := cloyuri_pudding
PRODUCT_SYSTEM_NAME := cloyuri_pudding
PRODUCT_BRAND := Xiaomi
PRODUCT_MODEL := 25113PN0EC
PRODUCT_MANUFACTURER := Xiaomi

# GMS
PRODUCT_GMS_CLIENTID_BASE := android-xiaomi

# Use the SM8850 CAF providers for this product.
PRODUCT_SOURCE_ROOT_DIRS += \
    -device/qcom/common \
    -device/qcom/vendor-common/memtrack \
    -vendor/qcom/opensource/core-utils/fwk-detect \
    -vendor/qcom/opensource/audio-kernel \
    -vendor/qcom/opensource/display-drivers \
    -vendor/qcom/opensource/dataipa \
    -vendor/aospa/interfaces/qcom/perf \
    -vendor/aospa/interfaces/qcom/btconfigstore \
    -vendor/aospa/interfaces/qcom/capabilityconfigstore

# Apply this product's source exclusions to legacy Make modules as well.
PRODUCT_IGNORE_ALL_ANDROIDMK := true
PRODUCT_ANDROIDMK_ALLOWLIST_FILE := device/xiaomi/pudding/androidmk-allowlist.mk

# Pudding uses its prebuilt SM8850 kernel.
PRODUCT_SOURCE_ROOT_DIRS += \
    -kernel_platform \
    -vendor/qcom/opensource/bt-kernel \
    -vendor/qcom/opensource/camera-kernel \
    -vendor/qcom/opensource/eva-kernel \
    -vendor/qcom/opensource/graphics-kernel \
    -vendor/qcom/opensource/mm-drivers \
    -vendor/qcom/opensource/mmrm-driver \
    -vendor/qcom/opensource/securemsm-kernel \
    -vendor/qcom/opensource/touch-drivers \
    -vendor/qcom/opensource/video-driver \
    -vendor/qcom/opensource/wlan/fw-api \
    -vendor/qcom/opensource/wlan/platform \
    -vendor/qcom/opensource/wlan/qca-wifi-host-cmn \
    -vendor/qcom/opensource/wlan/qcacld-3.0

# Other device targets are outside this independent pudding build.
PRODUCT_SOURCE_ROOT_DIRS += \
    -device/xiaomi/sm8550-platform-common \
    -device/xiaomi/fuxi \
    -device/xiaomi/sheng \
    -device/xiaomi/sm8550-common \
    -device/xiaomi/sepolicy \
    -device/xiaomi/sm8550-sheng-common \
    -vendor/xiaomi/sm8550-sheng-common \
    -vendor/xiaomi/sheng \
    -vendor/xiaomi/camera \
    -vendor/xiaomi/sm8550-common \
    -vendor/xiaomi/fuxi

# The pudding stock GNSS stack implements AIDL V4.
PRODUCT_SOURCE_ROOT_DIRS += -hardware/qcom/gps

# Vendor HALs are supplied by the pudding SM8850 stock stack.
PRODUCT_SOURCE_ROOT_DIRS += -vendor/qcom/common/vendor

# Use the SM8850 display, WLAN and audio providers.
PRODUCT_SOURCE_ROOT_DIRS += -hardware/qcom/display -vendor/qcom/opensource/audio-hal/primary-hal

# Export only the CAF SM8850 IPA, boot control and thermal modules to Make.
PRODUCT_SOURCE_ROOT_DIRS += \
    -vendor/qcom/opensource/data-ipa-cfg-mgr \
    -hardware/qcom/bootctrl \
    -vendor/qcom/opensource/thermal-hal

PRODUCT_SOONG_NAMESPACES += hardware/qcom-caf/sm8850 hardware/qcom-caf/bootctrl hardware/qcom-caf/sm8850/data-ipa-cfg-mgr hardware/qcom-caf/thermal
PRODUCT_SOURCE_ROOT_DIRS += -prebuilts/misc/protobuf_vendorcompat
PRODUCT_SOURCE_ROOT_DIRS += \
    -vendor/qcom/opensource/commonsys/cryptfs_hw \
    -vendor/qcom/opensource/crosvm-gunyah \
    -vendor/qcom/opensource/core-utils-vendor/qspainterface \
    -vendor/codeaurora/commonsys/packages/apps/SoundRecorder \
    -vendor/qcom/opensource/commonsys/fm

$(call soong_config_set,cloyuri_bootjars,qperformance,//device/xiaomi/pudding/bootjars:pudding_QPerformance)
$(call soong_config_set,cloyuri_bootjars,uxperformance,//device/xiaomi/pudding/bootjars:pudding_UxPerformance)
$(call soong_config_set,cloyuri_bootjars,wfdcommon,//device/xiaomi/pudding/bootjars:pudding_WfdCommon)

PRODUCT_SOURCE_ROOT_DIRS += -device/honor -vendor/honor

# Use a distinct install path so an in-place upgrade reads the new manifest.
PRODUCT_PACKAGE_NAME_OVERRIDES += QtiTelephonyCompat:CloyuriPuddingQtiTelephonyCompat
