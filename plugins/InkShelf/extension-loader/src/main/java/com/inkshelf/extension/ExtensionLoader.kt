package com.inkshelf.extension

import android.content.Context
import android.content.pm.PackageManager
import dalvik.system.DexClassLoader
import eu.kanade.tachiyomi.source.CatalogueSource
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.SourceFactory
import java.io.File

/** 一个扩展 APK 中被成功实例化的源，source 只在对应 DexClassLoader 存活期间有效。 */
class LoadedSource(
    @JvmField val extensionPackage: String,
    @JvmField val extensionLabel: String,
    @JvmField val extensionVersion: String,
    @JvmField val source: Source,
) {
    val id: Long get() = source.id
    val name: String get() = source.name
    val lang: String get() = (source as? CatalogueSource)?.lang ?: "all"
}

/** 单个扩展 APK 的加载结果；失败时 sources 为空，error 记录原因，不影响其他扩展。 */
class LoadedExtension(
    @JvmField val packageName: String,
    @JvmField val label: String,
    @JvmField val versionName: String,
    @JvmField val apkPath: String,
    @JvmField val sources: List<LoadedSource>,
    @JvmField val error: String?,
)

/**
 * 运行期扩展宿主：
 * 1. 读取 APK 的 tachiyomi.extension.class 元数据；
 * 2. 每个 APK 使用独立 DexClassLoader，父加载器暴露本模块的 eu.kanade.* 宿主 API；
 * 3. 反射实例化 SourceFactory 并调用 createSources()；
 * 4. 任何 LinkageError / 反射异常都只让当前扩展失败，不带走进程。
 */
class ExtensionLoader(private val context: Context) {

    private val hostClassLoader: ClassLoader = javaClass.classLoader

    fun scanInstalled(): List<LoadedExtension> {
        val pm = context.packageManager
        val packages = try {
            pm.getInstalledPackages(PackageManager.GET_META_DATA)
        } catch (t: Throwable) {
            return emptyList()
        }
        val out = ArrayList<LoadedExtension>()
        for (p in packages) {
            val ai = p.applicationInfo ?: continue
            val meta = ai.metaData ?: continue
            if (!meta.containsKey(META_CLASS)) continue
            val apk = File(ai.sourceDir)
            if (!apk.exists()) continue
            out.add(loadApk(apk, p.packageName, pm.getApplicationLabel(ai).toString(), p.versionName ?: ""))
        }
        return out
    }

    fun loadApk(apk: File, packageName: String = "", label: String = "", versionName: String = ""): LoadedExtension {
        var pkg = packageName
        var name = label
        var version = versionName
        try {
            val info = context.packageManager.getPackageArchiveInfo(apk.absolutePath, PackageManager.GET_META_DATA)
            if (info != null) {
                if (pkg.isEmpty()) pkg = info.packageName
                if (name.isEmpty()) name = info.applicationInfo?.let {
                    context.packageManager.getApplicationLabel(it).toString()
                } ?: info.packageName
                if (version.isEmpty()) version = info.versionName ?: ""
                val className = info.applicationInfo?.metaData?.getString(META_CLASS)
                if (className.isNullOrEmpty()) {
                    return LoadedExtension(pkg, name, version, apk.absolutePath, emptyList(), "APK 缺少 $META_CLASS 元数据")
                }
                return loadFactory(apk, pkg, name, version, className)
            }
            return LoadedExtension(pkg, name, version, apk.absolutePath, emptyList(), "APK 解析失败")
        } catch (t: Throwable) {
            return LoadedExtension(pkg, name, version, apk.absolutePath, emptyList(), describe(t))
        }
    }

    private fun loadFactory(apk: File, pkg: String, label: String, version: String, className: String): LoadedExtension {
        val outDir = File(context.codeCacheDir, "ext-" + pkg.hashCode().toString(16))
        if (!outDir.exists()) outDir.mkdirs()
        val loader = try {
            DexClassLoader(apk.absolutePath, outDir.absolutePath, null, hostClassLoader)
        } catch (t: Throwable) {
            return LoadedExtension(pkg, label, version, apk.absolutePath, emptyList(), "DexClassLoader 失败：" + describe(t))
        }
        val factory = try {
            val cls = Class.forName(className, true, loader)
            cls.getDeclaredConstructor().newInstance()
        } catch (t: Throwable) {
            return LoadedExtension(pkg, label, version, apk.absolutePath, emptyList(), "入口类加载失败：" + describe(t))
        }
        if (factory !is SourceFactory) {
            return LoadedExtension(pkg, label, version, apk.absolutePath, emptyList(), "入口类没有实现 SourceFactory")
        }
        val sources = try {
            factory.createSources()
        } catch (t: Throwable) {
            return LoadedExtension(pkg, label, version, apk.absolutePath, emptyList(), "createSources 失败：" + describe(t))
        }
        if (sources.isEmpty()) {
            return LoadedExtension(pkg, label, version, apk.absolutePath, emptyList(), "扩展返回了 0 个源")
        }
        val loaded = sources.map { LoadedSource(pkg, label, version, it) }
        return LoadedExtension(pkg, label, version, apk.absolutePath, loaded, null)
    }

    private fun describe(t: Throwable): String {
        val msg = t.message
        return t.javaClass.simpleName + (if (msg.isNullOrEmpty()) "" else "：" + msg)
    }

    /** 按包名加载已安装 APK，供搜索/详情/页列表按需复用。 */
    fun loadPackage(apk: File, pkg: String, label: String, version: String, className: String): LoadedExtension {
        return try {
            val outDir = File(context.codeCacheDir, "ext-" + pkg.hashCode().toString(16))
            outDir.mkdirs()
            val loader = DexClassLoader(apk.absolutePath, outDir.absolutePath, null, hostClassLoader)
            val cls = Class.forName(className, true, loader)
            val factory = cls.getDeclaredConstructor().newInstance()
            if (factory !is SourceFactory) {
                LoadedExtension(pkg, label, version, apk.absolutePath, emptyList(), "入口类没有实现 SourceFactory")
            } else {
                val sources = factory.createSources().map { LoadedSource(pkg, label, version, it) }
                LoadedExtension(pkg, label, version, apk.absolutePath, sources, null)
            }
        } catch (t: Throwable) {
            LoadedExtension(pkg, label, version, apk.absolutePath, emptyList(), "扩展加载失败：" + describe(t))
        }
    }

    companion object {
        const val META_CLASS = "tachiyomi.extension.class"
    }
}

