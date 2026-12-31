cmake_minimum_required(VERSION 3.22.1)
project(isla_vulkan_engine LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_CXX_EXTENSIONS OFF)

# ---------------------------------------------------------------------------
# Locate glslc shipped with the NDK shader-tools and embed SPIR-V at build time
# ---------------------------------------------------------------------------
if(CMAKE_HOST_WIN32)
    set(_isla_glslc_host "windows-x86_64")
    set(_isla_glslc_exe "glslc.exe")
elseif(CMAKE_HOST_APPLE)
    set(_isla_glslc_host "darwin-x86_64")
    set(_isla_glslc_exe "glslc")
else()
    set(_isla_glslc_host "linux-x86_64")
    set(_isla_glslc_exe "glslc")
endif()

set(GLSLC "")
set(_isla_host_dirs "${_isla_glslc_host}" "linux-x86_64" "windows-x86_64" "darwin-x86_64")
if(ANDROID_NDK)
    foreach(_host ${_isla_host_dirs})
        if(NOT GLSLC AND EXISTS "${ANDROID_NDK}/shader-tools/${_host}/${_isla_glslc_exe}")
            set(GLSLC "${ANDROID_NDK}/shader-tools/${_host}/${_isla_glslc_exe}")
        endif()
    endforeach()
endif()
if(NOT GLSLC)
    find_program(GLSLC NAMES glslc glslc.exe)
endif()
if(NOT GLSLC)
    message(FATAL_ERROR "glslc not found. Expected it under ANDROID_NDK/shader-tools/<host>/ or on PATH.")
endif()
message(STATUS "isla_vulkan_engine: using glslc at ${GLSLC}")

set(SHADER_GEN_DIR "${CMAKE_CURRENT_BINARY_DIR}/generated")
set(SHADER_GEN_HEADER "${SHADER_GEN_DIR}/shaders_gen.h")

add_custom_command(
    OUTPUT "${SHADER_GEN_HEADER}"
    COMMAND "${CMAKE_COMMAND}"
        "-DGLSLC=${GLSLC}"
        "-DSRC_DIR=${CMAKE_CURRENT_SOURCE_DIR}/shaders"
        "-DOUT_DIR=${SHADER_GEN_DIR}"
        "-DOUT=${SHADER_GEN_HEADER}"
        -P "${CMAKE_CURRENT_SOURCE_DIR}/embed_shaders.cmake"
    DEPENDS
        "${CMAKE_CURRENT_SOURCE_DIR}/shaders/scene.vert"
        "${CMAKE_CURRENT_SOURCE_DIR}/shaders/scene.frag"
        "${CMAKE_CURRENT_SOURCE_DIR}/embed_shaders.cmake"
    COMMENT "Compiling GLSL shaders to SPIR-V and embedding shaders_gen.h"
    VERBATIM
)
add_custom_target(isla_shaders DEPENDS "${SHADER_GEN_HEADER}")

# ---------------------------------------------------------------------------
# Native engine shared library
# ---------------------------------------------------------------------------
add_library(isla_engine SHARED
    vulkan_engine.cpp
    jni_bridge.cpp
)
add_dependencies(isla_engine isla_shaders)

target_include_directories(isla_engine PRIVATE
    "${SHADER_GEN_DIR}"
    "${CMAKE_CURRENT_SOURCE_DIR}"
)

target_compile_definitions(isla_engine PRIVATE
    VK_USE_PLATFORM_ANDROID_KHR=1
    VULKAN_ENGINE_LOG_TAG="IslaVulkan"
)

target_compile_options(isla_engine PRIVATE
    -O2
    -fvisibility=hidden
    -Wall
    -Wextra
    -Wno-unused-parameter
)

target_link_libraries(isla_engine
    vulkan
    android
    log
)
