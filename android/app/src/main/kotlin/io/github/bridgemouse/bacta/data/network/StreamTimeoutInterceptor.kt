package io.github.bridgemouse.bacta.data.network

import java.util.concurrent.TimeUnit
import okhttp3.Interceptor
import okhttp3.Response

/**
 * MX-4 can go quiet for a while between events when he is calling tools, so a chat reply gets a longer read timeout than the
 * 15 s every other request has; without this a slow answer would be cut off and reported as a lost connection.
 */
class StreamTimeoutInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val isChat = request.method == "POST" && request.url.encodedPath == CHAT_PATH
        return if (isChat) chain.withReadTimeout(CHAT_READ_TIMEOUT_SECONDS, TimeUnit.SECONDS).proceed(request) else chain.proceed(request)
    }

    private companion object {
        const val CHAT_PATH = "/api/mx4/chat"
        const val CHAT_READ_TIMEOUT_SECONDS = 120
    }
}
