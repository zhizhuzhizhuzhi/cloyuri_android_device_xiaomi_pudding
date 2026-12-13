$(call soong_config_set_bool,pudding_brightness,stock_fov,true)

PRODUCT_PACKAGES += \
    pudding_stock_fov_impl \
    pudding_stock_fov_mqsas \
    pudding_stock_fov_misight

PRODUCT_SYSTEM_EXT_PROPERTIES += \
    ro.miui.support.light.fov=1 \
    ro.miui.sensor.fov.factor=1.2 \
    ro.miui.support.light.virtualals.aon=1
