package com.m57.hermescontrol.data.remote

import com.m57.hermescontrol.data.local.AuthManager
import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException

/** Never send a former SSH tunnel address directly over the network. */
internal object RetiredSshTunnelInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        if (AuthManager.isRetiredTunnelUrl(chain.request().url.toString())) {
            throw IOException("SSH tunnel is no longer supported; enter the direct address")
        }
        return chain.proceed(chain.request())
    }
}
