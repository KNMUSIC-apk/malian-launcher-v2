cmake_minimum_required(VERSION 3.22.1)
project(malian_jni CXX)

add_library(malian_jni SHARED jvm_launcher.cpp)

find_library(LOG_LIB log)
find_library(DL_LIB dl)

target_link_libraries(malian_jni ${LOG_LIB} ${DL_LIB})
