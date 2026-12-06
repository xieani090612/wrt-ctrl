package com.wrt.ctrl

import org.json.JSONObject

/** /status 响应 */
data class Status(
    val ok: Boolean,
    val core: String?,
    val mode: String?,
    val port: Int,
    val running: Boolean,
    val groups: Map<String, String>
) {
    companion object {
        fun parse(o: JSONObject): Status {
            val g = mutableMapOf<String, String>()
            o.optJSONObject("groups")?.let { gs ->
                gs.keys().forEach { k -> g[k] = gs.optString(k) }
            }
            return Status(
                ok = o.optBoolean("ok"),
                core = o.optString("core").ifBlank { null },
                mode = o.optString("mode").ifBlank { null },
                port = o.optInt("port"),
                running = o.optBoolean("running"),
                groups = g
            )
        }
    }
}

/** 代理组 */
data class ProxyGroup(
    val name: String,
    val type: String,
    val now: String,
    val proxies: List<String>
) {
    companion object {
        fun parse(o: JSONObject): ProxyGroup {
            val list = mutableListOf<String>()
            o.optJSONArray("proxies")?.let { a ->
                for (i in 0 until a.length()) list.add(a.optString(i))
            }
            return ProxyGroup(
                name = o.optString("name"),
                type = o.optString("type"),
                now = o.optString("now"),
                proxies = list
            )
        }
    }
}
