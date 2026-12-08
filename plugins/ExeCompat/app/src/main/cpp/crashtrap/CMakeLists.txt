cmake_minimum_required(VERSION 3.22.1)
add_library(crashtrap SHARED crashtrap.c)
target_link_libraries(crashtrap log)
