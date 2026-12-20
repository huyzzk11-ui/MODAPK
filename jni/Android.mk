LOCAL_PATH := $(call my-dir)
include $(CLEAR_VARS)
LOCAL_MODULE := mod
LOCAL_SRC_FILES := main.cpp
LOCAL_LDLIBS := -llog -ldl
LOCAL_CPPFLAGS := -O2 -std=c++17 -fvisibility=hidden
include $(BUILD_SHARED_LIBRARY)
