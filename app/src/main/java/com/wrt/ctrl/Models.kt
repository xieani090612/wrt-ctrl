package com.wrt.ctrl

import org.json.JSONArray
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


/** 延迟测试结果：节点名 → 毫秒（-1 表示超时/失败） */
data class DelayResult(val delays: Map<String, Int>) {
    companion object {
        fun parse(o: JSONObject): DelayResult {
            val m = mutableMapOf<String, Int>()
            o.optJSONObject("delays")?.let { d ->
                d.keys().forEach { k -> m[k] = d.optInt(k, -1) }
            }
            return DelayResult(m)
        }
    }
}

/** 分流域选项 */
data class RulesetItem(val id: String, val name: String)

/** /rulesets 响应 */
data class Rulesets(val active: String, val items: List<RulesetItem>) {
    companion object {
        fun parse(o: JSONObject): Rulesets {
            val arr = o.optJSONArray("items") ?: JSONArray()
            val list = (0 until arr.length()).map { i ->
                val it = arr.optJSONObject(i)
                RulesetItem(it?.optString("id") ?: "", it?.optString("name") ?: "")
            }
            return Rulesets(o.optString("active"), list)
        }
    }
}
