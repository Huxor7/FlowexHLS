package com.makise.xixia.data

import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * 全局共享的 OkHttpClient：统一连接池、线程池与 128 并发 Dispatcher。
 * 预览大小估算、直链探测与下载引擎都复用同一实例，避免反复新建线程池与连接池；
 * 各 DownloadEngine 通过请求 Tag 中的 ownerId 隔离取消，互不影响。
 */
object SharedHttpClient {
    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            // OkHttp 默认单域名仅 5 个并发请求，会压制 64 线程分片下载；显式放开到 128
            .dispatcher(Dispatcher().apply {
                maxRequests = 128
                maxRequestsPerHost = 128
            })
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .build()
    }
}
