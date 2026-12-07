package com.wrt.ctrl

import android.os.Build
import android.os.Handler
import android.os.Looper
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * 控制中心磁贴：一键开关代理（rule ↔ direct）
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
        setLabel(tile, "切换中…")
        tile.updateTile()

        scope.launch {
            val st = api.status()
            if (st == null) {
                toast("连接失败，检查 R6S 地址")
                refreshTile()
                return@launch
            }
            val target = if (st.mode == "direct") "rule" else "direct"
            val ok = api.setMode(target)
            toast(
                when {
                    !ok -> "切换失败"
                    target == "rule" -> "代理已开启"
                    else -> "代理已关闭"
                }
            )
            Handler(Looper.getMainLooper()).postDelayed({ refreshTile() }, 700)
        }
    }

    private fun refreshTile() {
        scope.launch {
            val tile = qsTile ?: return@launch
            val st = api.status()
            when {
                st == null -> {
                    tile.state = Tile.STATE_UNAVAILABLE
                    setLabel(tile, "R6S 离线")
                    setSubtitle(tile, "无法连接")
                }
                st.mode == "rule" -> {
                    tile.state = Tile.STATE_ACTIVE
                    setLabel(tile, "代理 开")
                    setSubtitle(tile, st.groups.values.firstOrNull() ?: "规则模式")
                }
                st.mode == "global" -> {
                    tile.state = Tile.STATE_ACTIVE
                    setLabel(tile, "代理 全局")
                    setSubtitle(tile, st.groups.values.firstOrNull() ?: "全局代理")
                }
                st.mode == "direct" -> {
                    tile.state = Tile.STATE_INACTIVE
                    setLabel(tile, "代理 关")
                    setSubtitle(tile, "直连模式")
                }
                else -> {
                    tile.state = Tile.STATE_INACTIVE
                    setLabel(tile, "代理")
                    setSubtitle(tile, "")
                }
            }
            tile.updateTile()
        }
    }

    private fun setLabel(tile: Tile?, text: String) {
        if (tile == null) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.label = text
        }
    }

    private fun setSubtitle(tile: Tile?, text: String) {
        if (tile == null) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = text
        }
    }

    private fun toast(msg: String) {
        Handler(Looper.getMainLooper()).post {
            Toast.makeText(applicationContext, msg, Toast.LENGTH_SHORT).show()
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
