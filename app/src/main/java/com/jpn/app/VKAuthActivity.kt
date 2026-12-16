package com.jpn.app

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/** VK sign-in; cookies are read from WebView's HTTP cookie jar, not JavaScript. */
class VKAuthActivity : Activity() {
    private lateinit var statusText: TextView
    private lateinit var webView: WebView
    private val handler = Handler(Looper.getMainLooper())
    private var completed = false

    private val harvestRunnable = object : Runnable {
        override fun run() {
            if (completed || isFinishing) return
            tryHarvestCookies()
            if (!completed) handler.postDelayed(this, 1000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        JpnTheme.applyBeforeCreate(this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        root.setOnApplyWindowInsetsListener { view, insets ->
            view.setPadding(
                dp(12),
                dp(10) + insets.systemWindowInsetTop,
                dp(12),
                dp(10) + insets.systemWindowInsetBottom
            )
            insets
        }
        root.addView(TextView(this).apply {
            text = "Вход в аккаунт VK"
            textSize = 21f
            setPadding(dp(4), dp(4), dp(4), dp(8))
        })
        statusText = TextView(this).apply {
            text = "Войдите в VK. После успешного входа JPN сохранит сессию локально."
            textSize = 13f
            setPadding(dp(4), dp(2), dp(4), dp(8))
        }
        root.addView(statusText)

        webView = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView, url: String) {
                    statusText.text = "Ожидаю завершения входа в VK…"
                    tryHarvestCookies()
                }

                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                    val uri = request.url
                    val host = uri.host.orEmpty().lowercase()
                    val allowed = uri.scheme == "https" &&
                        (host == "vk.ru" || host.endsWith(".vk.ru") ||
                         host == "vk.com" || host.endsWith(".vk.com"))
                    if (!allowed) statusText.text = "Переход на внешний сайт заблокирован: $host"
                    return !allowed
                }
            }
        }
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true)
        root.addView(webView, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        ))
        root.addView(Button(this).apply {
            text = "Отмена"
            setOnClickListener { finish() }
        }, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ))

        setContentView(root)
        root.requestApplyInsets()
        JpnTheme.apply(this, root)
        webView.loadUrl("https://vk.ru/")
        handler.post(harvestRunnable)
    }

    private fun tryHarvestCookies() {
        if (completed) return
        val manager = CookieManager.getInstance()

        val remixsid = findCookie(
            manager,
            listOf("https://vk.ru/", "https://login.vk.ru/", "https://id.vk.ru/",
                   "https://vk.com/", "https://login.vk.com/", "https://id.vk.com/"),
            "remixsid"
        )
        val p = findCookie(
            manager,
            listOf("https://login.vk.ru/", "https://id.vk.ru/", "https://vk.ru/",
                   "https://login.vk.com/", "https://id.vk.com/", "https://vk.com/"),
            "p"
        )
        if (remixsid.isNullOrBlank() || p.isNullOrBlank()) return
        manager.flush()

        val cookieHeader = "remixsid=$remixsid; p=$p"
        runCatching { VKCookieStore.save(this, cookieHeader) }
            .onSuccess {
                completed = true
                handler.removeCallbacks(harvestRunnable)
                statusText.text = "Вход выполнен. Сессия зашифрована и сохранена на устройстве."
                Toast.makeText(this, "Авторизация VK сохранена", Toast.LENGTH_SHORT).show()
                setResult(RESULT_OK)
                handler.postDelayed({ finish() }, 700L)
            }
            .onFailure {
                statusText.text = "Не удалось безопасно сохранить сессию: ${it.javaClass.simpleName}"
            }
    }

    private fun findCookie(manager: CookieManager, urls: List<String>, name: String): String? {
        for (url in urls) {
            val raw = runCatching { manager.getCookie(url) }.getOrNull().orEmpty()
            for (part in raw.split(';')) {
                val pair = part.trim()
                val separator = pair.indexOf('=')
                if (separator <= 0) continue
                if (pair.substring(0, separator).trim() == name) {
                    return pair.substring(separator + 1).trim().takeIf { it.isNotEmpty() }
                }
            }
        }
        return null
    }

    override fun onDestroy() {
        handler.removeCallbacks(harvestRunnable)
        if (::webView.isInitialized) {
            webView.stopLoading()
            webView.webViewClient = WebViewClient()
            webView.destroy()
        }
        super.onDestroy()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
