package com.wrt.ctrl

import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Handler
import android.os.Looper
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * 控制中心磁贴：一键开关代理（切换 rule / direct 模式）
 */
class ProxyTileService : TileService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val api by lazy { Api(this) }

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        val tile = qsTile ?: return
        tile.state = Tile.STATE_UNAVAILABLE
        tile.updateTile()
        scope.launch {
            val st = api.status()
            if (st == null) {
                showMessage("连接失败，请检查 R6S 地址")
                refreshTile()
                return@launch
            }
            // 当前是 direct → 开代理(rule)；否则 → 关代理(direct)
            val target = if (st.mode == "direct") "rule" else "direct"
            val ok = api.setMode(target)
            showMessage(
                if (ok) {
                    if (target == "rule") "代理已开启" else "代理已关闭"
                } else "切换失败"
            )
            // 等 GUI 模式切换完成再刷新
            Handler(Looper.getMainLooper()).postDelayed({ refreshTile() }, 600)
        }
    }

    private fun refreshTile() {
        scope.launch {
            val tile = qsTile ?: return@launch
            val st = api.status()
            when {
                st == null -> {
                    tile.state = Tile.STATE_UNAVAILABLE
                    tile.label = "R6S 离线"
                    tile.subtitle = "无法连接"
                }
                st.mode == "rule" -> {
                    tile.state = Tile.STATE_ACTIVE
                    tile.label = "代理 开"
                    tile.subtitle = st.groups.values.firstOrNull() ?: "规则模式"
                }
                st.mode == "direct" -> {
                    tile.state = Tile.STATE_INACTIVE
                    tile.label = "代理 关"
                    tile.subtitle = "直连模式"
                }
                st.mode == "global" -> {
                    tile.state = Tile.STATE_ACTIVE
                    tile.label = "代理 全局"
                    tile.subtitle = st.groups.values.firstOrNull() ?: "全局代理"
                }
                else -> {
                    tile.state = Tile.STATE_INACTIVE
                    tile.label = "代理"
                }
            }
            tile.updateTile()
        }
    }

    private fun showMessage(msg: String) {
        // 用 Toast 在磁贴点击时提示
        Handler(Looper.getMainLooper()).post {
            android.widget.Toast.makeText(
                applicationContext, msg, android.widget.Toast.LENGTH_SHORT
            ).show()
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
