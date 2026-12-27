ifeq ($(TARGET_DEVICE),pudding)
# Track the extra descriptor source in incremental builds.
$(PRODUCT_OUT)/vbmeta.img: $(PUDDING_COUNTRYCODE_IMAGE)

# The two proprietary telephony modules still require the original Soong
# module name. Make exports android_app by its product-specific APK name.
ifneq ($(filter QtiTelephonyCompat:CloyuriPuddingQtiTelephonyCompat,$(PRODUCT_PACKAGE_NAME_OVERRIDES)),)
LOCAL_PATH := $(call my-dir)
include $(CLEAR_VARS)
LOCAL_MODULE := QtiTelephonyCompat
LOCAL_REQUIRED_MODULES := CloyuriPuddingQtiTelephonyCompat
include $(BUILD_PHONY_PACKAGE)
endif
endif
