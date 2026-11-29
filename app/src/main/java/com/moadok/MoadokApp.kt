package com.moadok

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import com.moadok.di.AppContainer
import okhttp3.OkHttpClient

class MoadokApp : Application(), SingletonImageLoader.Factory {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    /**
     * 이미지(프로필 사진·서비스 아이콘) 로더.
     * Wikimedia 썸네일 서버는 OkHttp 기본 User-Agent("okhttp/x.y.z") 요청을 403으로 막으므로 앱 이름을 붙입니다.
     */
    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components {
                add(OkHttpNetworkFetcherFactory(callFactory = {
                    OkHttpClient.Builder()
                        .addInterceptor { chain ->
                            chain.proceed(chain.request().newBuilder().header("User-Agent", USER_AGENT).build())
                        }
                        .build()
                }))
            }
            .build()

    companion object {
        const val USER_AGENT = "Moadok-Android/1.0 (subscription icons; github.com/Yu-moadok-team)"
    }
}
