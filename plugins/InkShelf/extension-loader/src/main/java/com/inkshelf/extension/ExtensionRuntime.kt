package com.inkshelf.extension

import android.content.Context
import android.content.pm.PackageManager
import eu.kanade.tachiyomi.source.CatalogueSource
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File

data class ExtManga(
    @JvmField val url: String,
    @JvmField val title: String,
    @JvmField val author: String,
    @JvmField val description: String,
    @JvmField val cover: String,
)

data class ExtChapter(
    @JvmField val url: String,
    @JvmField val title: String,
    @JvmField val number: Float,
)

data class ExtPage(@JvmField val index: Int, @JvmField val url: String)

fun interface MangaCallback { fun onResult(list: List<ExtManga>?, error: String?) }
fun interface ChapterCallback { fun onResult(list: List<ExtChapter>?, error: String?) }
fun interface PageCallback { fun onResult(list: List<ExtPage>?, error: String?) }

/**
 * app 侧访问扩展宿主的稳定入口：扫描、试加载，以及把 suspend Source API
 * 包成 Java 可调用的回调。每个扩展 APK 使用自己的 DexClassLoader。
 */
object ExtensionRuntime {
    @Volatile private var appContext: Context? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @JvmStatic
    fun init(context: Context) {
        appContext = context.applicationContext
        uy.kohesive.injekt.HostInjekt.application = context.applicationContext as? android.app.Application
    }

    @JvmStatic
    fun configureVersion(versionName: String, versionCode: Long) {
        eu.kanade.tachiyomi.AppInfo.versionName = versionName
        eu.kanade.tachiyomi.AppInfo.versionCode = versionCode
    }

    @JvmStatic
    fun scan(): List<LoadedExtension> {
        val c = appContext ?: return emptyList()
        return ExtensionLoader(c).scanInstalled()
    }

    @JvmStatic
    fun loadApk(apk: File): LoadedExtension {
        val c = appContext ?: return LoadedExtension("", "", "", apk.absolutePath, emptyList(), "宿主未初始化")
        return ExtensionLoader(c).loadApk(apk)
    }

    private fun findSource(pkg: String, sourceId: Long): Source? {
        val c = appContext ?: return null
        val ext = loadInstalledPackage(c, pkg) ?: return null
        return ext.sources.firstOrNull { it.id == sourceId }?.source
    }

    private fun loadInstalledPackage(c: Context, pkg: String): LoadedExtension? {
        return try {
            val info = c.packageManager.getApplicationInfo(pkg, PackageManager.GET_META_DATA)
            val meta = info.metaData?.getString(ExtensionLoader.META_CLASS) ?: return null
            val label = c.packageManager.getApplicationLabel(info).toString()
            ExtensionLoader(c).loadPackage(File(info.sourceDir), pkg, label, c.packageManager.getPackageInfo(pkg, 0).versionName ?: "", meta)
        } catch (t: Throwable) { null }
    }

    @JvmStatic
    fun search(pkg: String, sourceId: Long, query: String, cb: MangaCallback) {
        scope.launch {
            try {
                val source = findSource(pkg, sourceId) ?: throw IllegalException("扩展源不可用，可能已卸载或加载失败")
                val filters = try { source.getFilterList() } catch (t: Throwable) { FilterList() }
                val page = if (query.trim().isEmpty()) source.getPopularManga(1)
                           else source.getSearchManga(1, query.trim(), filters)
                cb.onResult(page.mangas.map {
                    ExtManga(it.url, it.title, it.author ?: "", it.description ?: "", it.thumbnail_url ?: "")
                }, null)
            } catch (t: Throwable) { cb.onResult(null, describe(t)) }
        }
    }

    @JvmStatic
    fun loadChapters(pkg: String, sourceId: Long, mangaUrl: String, title: String, author: String,
                     description: String, cover: String, cb: ChapterCallback) {
        scope.launch {
            try {
                val source = findSource(pkg, sourceId) ?: throw IllegalException("扩展源不可用")
                val stub = SManga.create().apply {
                    this.url = mangaUrl; this.title = title; this.author = author
                    this.description = description; this.thumbnail_url = cover
                }
                val update = source.getMangaUpdate(stub, emptyList(), true, true)
                cb.onResult(update.chapters.map { ExtChapter(it.url, it.name, it.chapter_number) }, null)
            } catch (t: Throwable) { cb.onResult(null, describe(t)) }
        }
    }

    @JvmStatic
    fun loadPages(pkg: String, sourceId: Long, chapterUrl: String, chapterTitle: String, cb: PageCallback) {
        scope.launch {
            try {
                val source = findSource(pkg, sourceId) ?: throw IllegalException("扩展源不可用")
                val ch = SChapter.create().apply { this.url = chapterUrl; this.name = chapterTitle }
                val pages = source.getPageList(ch)
                cb.onResult(pages.mapIndexed { i, p -> ExtPage(i, p.imageUrl ?: p.url) }, null)
            } catch (t: Throwable) { cb.onResult(null, describe(t)) }
        }
    }

    @JvmStatic
    fun loadPagesBlocking(pkg: String, sourceId: Long, chapterUrl: String, chapterTitle: String): List<ExtPage> {
        return kotlinx.coroutines.runBlocking {
            try {
                val source = findSource(pkg, sourceId) ?: return@runBlocking emptyList()
                val ch = SChapter.create().apply { this.url = chapterUrl; this.name = chapterTitle }
                source.getPageList(ch).mapIndexed { i, p -> ExtPage(i, p.imageUrl ?: p.url) }
            } catch (t: Throwable) { emptyList() }
        }
    }

    @JvmStatic
    fun sourceInfo(pkg: String, sourceId: Long): String {
        val s = findSource(pkg, sourceId) ?: return ""
        return s.name + " · " + ((s as? CatalogueSource)?.lang ?: "all")
    }

    private fun describe(t: Throwable): String {
        val msg = t.message
        return t.javaClass.simpleName + (if (msg.isNullOrEmpty()) "" else "：" + msg)
    }

    private class IllegalException(message: String) : Exception(message)
}
