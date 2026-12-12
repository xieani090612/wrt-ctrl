package com.wrt.ctrl

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** R6S 中转 API 客户端 */
class Api(private val ctx: Context) {

    private fun request(path: String, method: String = "GET"): JSONObject? {
        val url = URL(Prefs.baseUrl(ctx) + path)
        val conn = url.openConnection() as HttpURLConnection
        return try {
            conn.requestMethod = method
            conn.connectTimeout = 6000
            conn.readTimeout = 15000
            conn.setRequestProperty("Accept", "application/json")
            if (method == "POST") {
                conn.doOutput = true
                conn.outputStream.use { it.write(ByteArray(0)) }
            }
            val code = conn.responseCode
            val body = if (code in 200..299) {
                conn.inputStream.bufferedReader().readText()
            } else {
                conn.errorStream?.bufferedReader()?.readText() ?: ""
            }
            if (body.isBlank()) null else JSONObject(body)
        } catch (e: Exception) {
            null
        } finally {
            conn.disconnect()
        }
    }

    suspend fun status(): Status? = withContext(Dispatchers.IO) {
        request("/status")?.let {
            try { Status.parse(it) } catch (e: Exception) { null }
        }
    }

    suspend fun groups(): List<ProxyGroup>? = withContext(Dispatchers.IO) {
        request("/groups")?.let { o ->
            try {
                val arr = o.optJSONArray("groups") ?: return@let emptyList()
                (0 until arr.length()).map { ProxyGroup.parse(arr.getJSONObject(it)) }
            } catch (e: Exception) { null }
        }
    }

    /** 测试某代理组下所有节点延迟 */
    suspend fun testAllDelays(group: String): DelayResult? = withContext(Dispatchers.IO) {
        val g = URLEncoder.encode(group, "UTF-8")
        request("/delay?group=$g")?.let {
            try { DelayResult.parse(it) } catch (e: Exception) { null }
        }
    }

    /** 测试单个节点延迟 */
    suspend fun testOneDelay(name: String): Int = withContext(Dispatchers.IO) {
        val n = URLEncoder.encode(name, "UTF-8")
        request("/delayone?name=$n")?.optInt("delay", -1) ?: -1
    }

    suspend fun setMode(mode: String): Boolean = withContext(Dispatchers.IO) {
        request("/mode?value=$mode", "POST")?.optBoolean("ok") ?: false
    }

    suspend fun select(group: String, name: String): Boolean = withContext(Dispatchers.IO) {
        val g = URLEncoder.encode(group, "UTF-8")
        val n = URLEncoder.encode(name, "UTF-8")
        request("/select?group=$g&name=$n", "POST")?.optBoolean("ok") ?: false
    }

    /** 分流域列表 */
    suspend fun rulesets(): Rulesets? = withContext(Dispatchers.IO) {
        request("/rulesets")?.let {
            try { Rulesets.parse(it) } catch (e: Exception) { null }
        }
    }

    /** 切换分流域（strict / full） */
    suspend fun setRuleset(id: String): Boolean = withContext(Dispatchers.IO) {
        val n = URLEncoder.encode(id, "UTF-8")
        request("/ruleset?name=$n", "POST")?.optBoolean("ok") ?: false
    }
}
