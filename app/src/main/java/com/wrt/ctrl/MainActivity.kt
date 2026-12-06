package com.wrt.ctrl

import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.wrt.ctrl.databinding.ActivityMainBinding
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var b: ActivityMainBinding
    private val api by lazy { Api(this) }
    private val groupAdapter = GroupAdapter { group, node ->
        lifecycleScope.launch {
            val ok = api.select(group, node)
            Toast.makeText(
                this@MainActivity,
                if (ok) "已切换到 $node" else "切换失败",
                Toast.LENGTH_SHORT
            ).show()
            refresh()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityMainBinding.inflate(layoutInflater)
        setContentView(b.root)

        b.recycler.layoutManager = LinearLayoutManager(this)
        b.recycler.adapter = groupAdapter

        b.swipe.setOnRefreshListener { refresh() }

        b.fabDark.setOnClickListener {
            val night = resources.configuration.uiMode and
                    android.content.res.Configuration.UI_MODE_NIGHT_MASK
            val target = if (night == android.content.res.Configuration.UI_MODE_NIGHT_YES)
                AppCompatDelegate.MODE_NIGHT_NO
            else
                AppCompatDelegate.MODE_NIGHT_YES
            AppCompatDelegate.setDefaultNightMode(target)
        }

        b.fabSettings.setOnClickListener { showSettings() }

        b.cardStatus.setOnClickListener { refresh() }

        b.btnRule.setOnClickListener { setMode("rule") }
        b.btnDirect.setOnClickListener { setMode("direct") }
        b.btnGlobal.setOnClickListener { setMode("global") }

        refresh()
    }

    private fun setMode(mode: String) {
        lifecycleScope.launch {
            b.progress.visibility = View.VISIBLE
            val ok = api.setMode(mode)
            b.progress.visibility = View.GONE
            Toast.makeText(
                this@MainActivity,
                if (ok) "模式: $mode" else "切换失败",
                Toast.LENGTH_SHORT
            ).show()
            refresh()
        }
    }

    private fun refresh() {
        lifecycleScope.launch {
            b.progress.visibility = View.VISIBLE
            val st = api.status()
            b.swipe.isRefreshing = false

            if (st == null) {
                b.tvCore.text = "离线"
                b.tvMode.text = "无法连接 R6S"
                b.tvSummary.text = Prefs.getHost(this@MainActivity)
                b.recycler.visibility = View.GONE
                b.tvEmpty.visibility = View.VISIBLE
                b.tvEmpty.text = "连接失败\n检查 R6S 地址和网络"
                b.progress.visibility = View.GONE
                return@launch
            }

            b.tvCore.text = st.core ?: "未知"
            b.tvMode.text = when (st.mode) {
                "rule" -> "规则模式 (分流)"
                "global" -> "全局代理"
                "direct" -> "直连模式 (代理关闭)"
                else -> st.mode ?: "-"
            }
            b.tvSummary.text = Prefs.getHost(this@MainActivity)

            // 高亮当前模式按钮
            highlightMode(st.mode)

            val groups = api.groups() ?: emptyList()
            if (groups.isEmpty()) {
                b.recycler.visibility = View.GONE
                b.tvEmpty.visibility = View.VISIBLE
                b.tvEmpty.text = "没有代理组"
            } else {
                b.recycler.visibility = View.VISIBLE
                b.tvEmpty.visibility = View.GONE
                groupAdapter.submit(groups)
            }
            b.progress.visibility = View.GONE
        }
    }

    private fun highlightMode(mode: String?) {
        val active = androidx.core.content.ContextCompat.getColor(this, R.color.brand)
        val normal = androidx.core.content.ContextCompat.getColor(this, R.color.text_secondary)
        b.btnRule.setTextColor(if (mode == "rule") active else normal)
        b.btnDirect.setTextColor(if (mode == "direct") active else normal)
        b.btnGlobal.setTextColor(if (mode == "global") active else normal)
    }

    private fun showSettings() {
        val ll = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(56, 32, 56, 0)
        }
        val etHost = EditText(this).apply {
            hint = "R6S 地址"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            setText(Prefs.getHost(this@MainActivity))
        }
        val etPort = EditText(this).apply {
            hint = "端口"
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(Prefs.getPort(this@MainActivity))
        }
        ll.addView(etHost)
        ll.addView(etPort)

        AlertDialog.Builder(this)
            .setTitle("R6S 连接设置")
            .setView(ll)
            .setPositiveButton("保存") { _, _ ->
                Prefs.setHost(this, etHost.text.toString())
                Prefs.setPort(this, etPort.text.toString())
                refresh()
            }
            .setNegativeButton("取消", null)
            .show()
    }
}
