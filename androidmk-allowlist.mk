# Evaluated by main.mk after the module finder has populated Android.mk.list.
pudding_androidmk_excluded_paths := $(addsuffix /%,$(patsubst -%,%,$(filter -%,$(PRODUCT_SOURCE_ROOT_DIRS))))
allowed_androidmk_files += $(filter-out $(pudding_androidmk_excluded_paths),$(file <$(OUT_DIR)/.module_paths/Android.mk.list))
pudding_androidmk_excluded_paths :=
