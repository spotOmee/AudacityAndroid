cmake_minimum_required(VERSION 3.22.1)
project("audacity_dsp")

add_library(audacity_dsp SHARED
    audacity_dsp.cpp
)

find_library(log-lib log)

target_link_libraries(audacity_dsp
    ${log-lib}
    m
)
