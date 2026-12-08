package uy.kohesive.injekt

import android.app.Application
import android.content.Context
import uy.kohesive.injekt.api.InjektScope
import eu.kanade.tachiyomi.network.NetworkHelper
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import java.lang.reflect.Type

/** 极简 Injekt 兼容层：扩展只需要 Application/Context 这两个宿主单例。 */
object HostInjekt {
    @Volatile var application: Application? = null

    val json: Json = Json {
        isLenient = true
        ignoreUnknownKeys = true
        explicitNulls = false
        coerceInputValues = true
        encodeDefaults = true
    }

    val network by lazy { NetworkHelper(application) }
    val client: OkHttpClient get() = network.client
}

private object Scope : InjektScope {
    override fun getInstance(type: Type): Any? {
        val app = HostInjekt.application
        return when (type) {
            Application::class.java -> app
            Context::class.java -> app
            Json::class.java -> HostInjekt.json
            NetworkHelper::class.java -> HostInjekt.network
            OkHttpClient::class.java -> HostInjekt.client
            else -> null
        }
    }
}

fun getInjekt(): InjektScope = Scope
