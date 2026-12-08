package uy.kohesive.injekt.api

import java.lang.reflect.ParameterizedType
import java.lang.reflect.Type

interface InjektFactory {
    fun getInstance(type: Type): Any?
}

interface InjektScope : InjektFactory

/** 捕获 FullTypeReference<Application> 的实际泛型，扩展通过它向宿主取 Application。 */
open class FullTypeReference<T> {
    val type: Type by lazy {
        val t = javaClass.genericSuperclass
        if (t is ParameterizedType) t.actualTypeArguments[0] else Any::class.java
    }
}
