cmake_minimum_required(VERSION 3.22.1)
project("deltavision")

set(OPENCV_DIR ${CMAKE_SOURCE_DIR}/opencv/sdk/native/jni)
find_package(OpenCV REQUIRED)

add_library(deltavision SHARED
            jni_bridge.cpp
            detector.cpp)

find_library(log-lib log)
target_link_libraries(deltavision ${OpenCV_LIBS} ${log-lib})
