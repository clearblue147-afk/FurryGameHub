cmake_minimum_required(VERSION 3.22.1)
project("homedeckcore")
add_library(homedeckcore SHARED native-core.cpp)
target_link_libraries(homedeckcore log)
