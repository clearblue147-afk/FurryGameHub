package eu.kanade.tachiyomi.network

import okhttp3.Response

class HttpException(val response: Response) : Exception("HTTP ${response.code} ${response.message}")
