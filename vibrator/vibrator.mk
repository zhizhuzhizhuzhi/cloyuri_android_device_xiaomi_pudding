# The stock HAL packages supply pudding's vibrator service and libraries.
PRODUCT_SOURCE_ROOT_DIRS += -vendor/qcom/opensource/vibrator
# Replace the generic service with the original318 implementation.
PRODUCT_PACKAGES := $(filter-out vendor.qti.hardware.vibrator.service,$(PRODUCT_PACKAGES))
PRODUCT_PACKAGES += \
    PuddingStockVibrator \
    PuddingStockVibratorCL \
    PuddingStockVibratorExt \
    PuddingStockAacHaptics \
    PuddingStockAgmDevice
PRODUCT_ODM_PROPERTIES += \
    ro.odm.mm.vibrator.sys_path=/sys/class/qcom-haptics \
    ro.odm.mm.vibrator.device_type=agm \
    ro.odm.mm.vibrator.resonant_frequency=170 \
    ro.odm.mm.vibrator.slide_effect_protect_time=35 \
    ro.odm.mm.vibrator.audio_haptic_support=true \
    ro.odm.mm.vibrator.lowPowerMode=true
PRODUCT_VENDOR_PROPERTIES += persist.vendor.audio.vibrator.vibratorQCOM=true
PRODUCT_COPY_FILES += device/xiaomi/pudding/vibrator/init.pudding-stock-vibrator.rc:$(TARGET_COPY_OUT_VENDOR)/etc/init/vendor.qti.hardware.vibrator.rc
PRODUCT_COPY_FILES += $(call find-copy-subdir-files,*,device/xiaomi/pudding/vibrator/firmware,$(TARGET_COPY_OUT_ODM)/firmware)
