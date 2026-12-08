# 保留 JNI 入口名称，避免 native 库按名字找不到方法
-keepclasseswithmembernames,includedescriptorclasses class * {
    native <methods>;
}

# BouncyCastle 通过反射加载算法实现，必须保留包结构和算法类
-keep class org.bouncycastle.** { *; }
-dontwarn org.bouncycastle.**
-keep class com.dorkbox.** { *; }
-dontwarn com.dorkbox.**

# AndroidX / 生命周期反射
-keep class androidx.lifecycle.** { *; }
-dontwarn androidx.**

# 资源与 JSON 模型字段（AppStore/PendingImportStore 使用手写 JSON，不依赖反射）
-keepclassmembers class com.winlator.execompat.AppStore$AppEntry { *; }
-keepclassmembers class com.winlator.execompat.PendingImportStore$Task { *; }

# 保留行号用于崩溃定位，不保留源码文件名
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-dontwarn org.slf4j.**
