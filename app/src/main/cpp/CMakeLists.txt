# Rr Pro EQ — native DSP graph (C++17, STL-free core, Oboe-ready callback target)
cmake_minimum_required(VERSION 3.22.1)
project(rrproeq_dsp LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

add_library(rrproeqdsp SHARED
        dsp_graph.cpp
        biquad.cpp
        compressor.cpp
        limiter.cpp)

find_library(log_lib log)
target_link_libraries(rrproeqdsp ${log_lib})

# Pastikan simbol JNI hanya yang diekspor (pengurangan ukuran .so)
target_compile_options(rrproeqdsp PRIVATE -fvisibility=hidden -O3)
