#
# Copyright (C) 2023 The Android Open Source Project
#
# SPDX-License-Identifier: Apache-2.0
#

DEVICE_PATH := device/xiaomi/pudding
include $(DEVICE_PATH)/kernel.mk
KERNEL_PATH := $(PUDDING_KERNEL_PATH)

# Inherit from sm8850-common
include device/xiaomi/sm8850-common/BoardConfigCommon.mk
BOARD_VENDOR_SEPOLICY_DIRS += device/xiaomi/pudding/sepolicy/vendor

# Display
TARGET_SCREEN_DENSITY := 520

# Dtb/o
BOARD_PREBUILT_DTBOIMAGE := $(KERNEL_PATH)/dtbo.img
BOARD_PREBUILT_DTBIMAGE_DIR := $(KERNEL_PATH)/dtb

TARGET_NO_KERNEL_OVERRIDE := true
TARGET_KERNEL_SOURCE := $(KERNEL_PATH)/kernel-headers

# Kernel modules
BOARD_VENDOR_RAMDISK_KERNEL_MODULES_LOAD := $(strip $(shell cat $(KERNEL_PATH)/vendor_ramdisk/modules.load))
BOARD_VENDOR_RAMDISK_RECOVERY_KERNEL_MODULES_LOAD := $(strip $(shell cat $(KERNEL_PATH)/vendor_ramdisk/modules.load.recovery))
BOARD_VENDOR_KERNEL_MODULES_LOAD := $(strip $(shell cat $(KERNEL_PATH)/vendor_dlkm/modules.load))

# Properties
TARGET_PRODUCT_PROP += $(DEVICE_PATH)/configs/properties/product.prop
TARGET_ODM_PROP += $(DEVICE_PATH)/configs/properties/odm.prop
TARGET_VENDOR_PROP += $(DEVICE_PATH)/configs/properties/vendor.prop

# Inherit from the proprietary version
include vendor/xiaomi/pudding/BoardConfigVendor.mk
TARGET_BOARD_KERNEL_HEADERS += $(KERNEL_PATH)/kernel-headers

# Dedicated recovery partition; no legacy recovery-from-boot patch.
BOARD_USES_FULL_RECOVERY_IMAGE := true

# Development builds use platform test keys. Release signing uses an explicit
# signing configuration passed to vendor/cloyuri/build/tools/release-fastboot.py.

# Kernel and DLKM are supplied as one matched device bundle.
TARGET_KERNEL_DLKM_DISABLE := true

# Preserve the daily-build device policies without changing the common system templates.
$(call soong_config_set_bool,qtiwifi,disable_csi,true)
$(call soong_config_set_bool,cloyuri_gallery,disable_c2pa,true)
