package com.zeyad.iosliquidnotifications

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import android.webkit.JavascriptInterface
import android.webkit.WebSettings
import android.webkit.WebView
import android.widget.Toast

/**
 * Companion Liquid Glass Control Center matching iOS 27's Settings -> Appearance -> Liquid Glass
 * with a live interactive Clear-to-Tinted notification preview and direct shortcut to HyperOS
 * Notification shade settings.
 */
class MainActivity : Activity() {

    fun isModuleActive(): Boolean = false

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.parseColor("#0B1628")
        window.navigationBarColor = Color.parseColor("#0B1628")

        val webView = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.cacheMode = WebSettings.LOAD_NO_CACHE
            setBackgroundColor(Color.parseColor("#0B1628"))
            addJavascriptInterface(PrefsBridge(), "IosNotifBridge")
            loadDataWithBaseURL(null, buildHtml(), "text/html", "UTF-8", null)
        }
        setContentView(webView)
    }

    inner class PrefsBridge {

        @JavascriptInterface
        fun isActive(): Boolean = isModuleActive()

        @JavascriptInterface
        fun getBool(key: String, def: Boolean): Boolean {
            val (sp, _) = ModulePrefs.openWritablePrefs(this@MainActivity)
            return sp.getBoolean(key, def)
        }

        @JavascriptInterface
        fun setBool(key: String, value: Boolean) {
            val (sp, _) = ModulePrefs.openWritablePrefs(this@MainActivity)
            sp.edit().putBoolean(key, value).apply()
            if (key == ModulePrefs.KEY_ENABLED) {
                ModulePrefs.setIos27StyleGlobal(this@MainActivity, value)
            }
        }

        @JavascriptInterface
        fun getInt(key: String, def: Int): Int {
            val (sp, _) = ModulePrefs.openWritablePrefs(this@MainActivity)
            return sp.getInt(key, def)
        }

        @JavascriptInterface
        fun setInt(key: String, value: Int) {
            val (sp, _) = ModulePrefs.openWritablePrefs(this@MainActivity)
            sp.edit().putInt(key, value).apply()
        }

        @JavascriptInterface
        fun openNotificationShadeSettings() {
            runOnUiThread {
                try {
                    val intent = Intent(Settings.ACTION_ALL_APPS_NOTIFICATION_SETTINGS)
                    startActivity(intent)
                } catch (_: Throwable) {
                    try {
                        startActivity(Intent(Settings.ACTION_SETTINGS))
                    } catch (_: Throwable) {
                        Toast.makeText(this@MainActivity, "Open Settings -> Notifications & status bar -> Notification shade", Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    private fun buildHtml(): String = """
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1.0, user-scalable=no">
<title>iOS 27 Notifications</title>
<style>
  :root {
    --bg-top: #0B1628;
    --bg-mid: #102A4C;
    --bg-bot: #091322;
    --accent: #0A84FF;
    --glass-fill: rgba(255, 255, 255, 0.14);
    --glass-rim: rgba(255, 255, 255, 0.28);
    --text-main: #F8FAFC;
    --text-sub: rgba(226, 232, 240, 0.72);
  }
  * { box-sizing: border-box; -webkit-tap-highlight-color: transparent; }
  body {
    margin: 0;
    padding: 20px 16px 36px;
    font-family: -apple-system, BlinkMacSystemFont, "SF Pro Display", "Segoe UI", Roboto, sans-serif;
    background: radial-gradient(circle at 20% 0%, #1D4E89 0%, var(--bg-top) 48%, var(--bg-bot) 100%);
    color: var(--text-main);
    min-height: 100vh;
  }
  .header {
    display: flex;
    align-items: center;
    justify-content: space-between;
    margin-bottom: 18px;
  }
  .title { font-size: 24px; font-weight: 700; letter-spacing: -0.4px; }
  .subtitle { font-size: 13px; color: var(--text-sub); margin-top: 2px; }
  .badge {
    padding: 6px 12px;
    border-radius: 999px;
    font-size: 12px;
    font-weight: 600;
    border: 1px solid rgba(255,255,255,0.22);
    backdrop-filter: blur(18px);
  }
  .badge.on { background: rgba(48, 209, 88, 0.2); color: #5CE67E; border-color: rgba(48, 209, 88, 0.45); }
  .badge.off { background: rgba(255, 159, 10, 0.2); color: #FFB340; border-color: rgba(255, 159, 10, 0.45); }

  /* Live Wallpaper Stage */
  .stage {
    position: relative;
    border-radius: 28px;
    padding: 20px 14px 24px;
    margin-bottom: 18px;
    background: linear-gradient(155deg, #2563EB 0%, #0EA5E9 45%, #0369A1 100%);
    box-shadow: inset 0 1px 1px rgba(255,255,255,0.35), 0 18px 36px rgba(0,0,0,0.35);
    overflow: hidden;
  }
  .stage::before {
    content: "";
    position: absolute;
    width: 180px; height: 180px;
    right: -30px; top: -40px;
    background: radial-gradient(circle, rgba(255,255,255,0.42) 0%, rgba(255,255,255,0) 70%);
    pointer-events: none;
  }
  .stage-clock {
    text-align: center;
    font-size: 42px;
    font-weight: 700;
    letter-spacing: -1.5px;
    color: rgba(255,255,255,0.92);
    margin-bottom: 14px;
    text-shadow: 0 2px 14px rgba(0,0,0,0.18);
  }
  .notif-card {
    position: relative;
    display: flex;
    align-items: center;
    gap: 12px;
    padding: 12px 14px;
    border-radius: 24px;
    backdrop-filter: blur(22px) saturate(140%);
    -webkit-backdrop-filter: blur(22px) saturate(140%);
    border: 1px solid rgba(255,255,255,0.42);
    box-shadow: 0 10px 24px rgba(0,0,0,0.20), inset 0 1px 0 rgba(255,255,255,0.55);
    transition: background 0.12s ease, border-color 0.12s ease;
  }
  .notif-card + .notif-card { margin-top: 10px; }
  .notif-stack-peek {
    height: 9px;
    margin: -4px 16px 0;
    border-radius: 0 0 18px 18px;
    background: rgba(255,255,255,0.22);
    border: 1px solid rgba(255,255,255,0.22);
    border-top: none;
  }
  .app-icon {
    width: 38px; height: 38px;
    border-radius: 10px;
    flex-shrink: 0;
    display: grid;
    place-items: center;
    font-weight: 700;
    font-size: 16px;
    color: #fff;
    box-shadow: 0 3px 10px rgba(0,0,0,0.22);
  }
  .icon-msg { background: linear-gradient(180deg, #34C759, #248A3D); }
  .icon-mail { background: linear-gradient(180deg, #38BDF8, #0284C7); }
  .notif-body { flex: 1; min-width: 0; }
  .notif-top { display: flex; justify-content: space-between; align-items: baseline; gap: 8px; }
  .notif-title { font-size: 14.5px; font-weight: 700; color: #0F172A; }
  .notif-time { font-size: 11.5px; color: rgba(15,23,42,0.58); flex-shrink: 0; }
  .notif-text { font-size: 13px; color: rgba(15,23,42,0.82); margin-top: 2px; line-height: 1.3; }

  .panel {
    background: var(--glass-fill);
    border: 1px solid var(--glass-rim);
    border-radius: 22px;
    padding: 6px 16px;
    margin-bottom: 14px;
    backdrop-filter: blur(20px);
  }
  .row {
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding: 13px 0;
    border-bottom: 1px solid rgba(255,255,255,0.08);
  }
  .row:last-child { border-bottom: none; }
  .row-title { font-size: 15px; font-weight: 600; }
  .row-desc { font-size: 12px; color: var(--text-sub); margin-top: 2px; }

  .slider-wrap { padding: 14px 0 10px; }
  .slider-labels {
    display: flex;
    justify-content: space-between;
    font-size: 12px;
    color: var(--text-sub);
    margin-bottom: 8px;
  }
  input[type="range"] {
    width: 100%;
    accent-color: var(--accent);
    height: 6px;
  }

  .switch {
    position: relative;
    width: 48px; height: 28px;
    flex-shrink: 0;
  }
  .switch input { opacity: 0; width: 0; height: 0; }
  .track {
    position: absolute; inset: 0;
    border-radius: 999px;
    background: rgba(255,255,255,0.22);
    transition: background 0.2s;
  }
  .track::after {
    content: "";
    position: absolute;
    left: 3px; top: 3px;
    width: 22px; height: 22px;
    border-radius: 50%;
    background: #fff;
    box-shadow: 0 2px 6px rgba(0,0,0,0.28);
    transition: transform 0.2s;
  }
  .switch input:checked + .track { background: #30D158; }
  .switch input:checked + .track::after { transform: translateX(20px); }

  .cta {
    width: 100%;
    padding: 15px;
    border: 1px solid rgba(255,255,255,0.28);
    border-radius: 18px;
    background: linear-gradient(180deg, #0A84FF, #0066D6);
    color: #fff;
    font-size: 15px;
    font-weight: 600;
    box-shadow: 0 8px 22px rgba(10, 132, 255, 0.35);
    cursor: pointer;
  }
</style>
</head>
<body>
  <div class="header">
    <div>
      <div class="title">iOS 27 Notifications</div>
      <div class="subtitle">HyperOS 4 · Liquid Glass Engine</div>
    </div>
    <div id="statusBadge" class="badge off">Inactive</div>
  </div>

  <div class="stage">
    <div class="stage-clock">10:33</div>
    <div id="previewCard1" class="notif-card">
      <div class="app-icon icon-msg">W</div>
      <div class="notif-body">
        <div class="notif-top">
          <div class="notif-title">Zeyad</div>
          <div class="notif-time">now</div>
        </div>
        <div class="notif-text">iOS 27 Liquid Glass notifications are live on HyperOS 4.</div>
      </div>
    </div>
    <div id="previewCard2" class="notif-card">
      <div class="app-icon icon-mail">M</div>
      <div class="notif-body">
        <div class="notif-top">
          <div class="notif-title">Messages</div>
          <div class="notif-time">2m ago</div>
        </div>
        <div class="notif-text">Drag the Clear ↔ Tinted slider below to calibrate frost & rim contrast.</div>
      </div>
    </div>
    <div class="notif-stack-peek"></div>
  </div>

  <div class="panel">
    <div class="slider-wrap">
      <div class="row-title" style="margin-bottom:8px;">iOS 27 Liquid Glass Slider (<span id="sliderVal">50</span>%)</div>
      <div class="slider-labels">
        <span>Clear</span>
        <span>Default</span>
        <span>Tinted</span>
      </div>
      <input id="glassSlider" type="range" min="0" max="100" value="50" />
    </div>
  </div>

  <div class="panel">
    <div class="row">
      <div>
        <div class="row-title">iOS 27 Notification Style</div>
        <div class="row-desc">Synced with the 3rd card in Notification shade</div>
      </div>
      <label class="switch"><input id="swEnabled" type="checkbox" checked><span class="track"></span></label>
    </div>
    <div class="row">
      <div>
        <div class="row-title">38dp Squircle App Icons</div>
        <div class="row-desc">Continuous iOS app icon framing on left</div>
      </div>
      <label class="switch"><input id="swSquircle" type="checkbox" checked><span class="track"></span></label>
    </div>
    <div class="row">
      <div>
        <div class="row-title">Hide Android Expand Arrow</div>
        <div class="row-desc">Clean iOS top-right timestamp alignment</div>
      </div>
      <label class="switch"><input id="swChevron" type="checkbox" checked><span class="track"></span></label>
    </div>
    <div class="row">
      <div>
        <div class="row-title">Liquid Glass Pill Actions</div>
        <div class="row-desc">Translucent pill buttons when expanded</div>
      </div>
      <label class="switch"><input id="swPills" type="checkbox" checked><span class="track"></span></label>
    </div>
    <div class="row">
      <div>
        <div class="row-title">iOS 27 Specular Rim Edge</div>
        <div class="row-desc">Darkened outer edge + bright inner highlight</div>
      </div>
      <label class="switch"><input id="swRim" type="checkbox" checked><span class="track"></span></label>
    </div>
  </div>

  <button class="cta" onclick="IosNotifBridge.openNotificationShadeSettings()">Open Notification Shade Settings</button>

<script>
  const bridge = window.IosNotifBridge;
  function updatePreview(val) {
    document.getElementById('sliderVal').textContent = val;
    const t = val / 100;
    const alpha = (0.52 + t * 0.42).toFixed(2);
    const bg = 'rgba(248, 250, 253, ' + alpha + ')';
    document.getElementById('previewCard1').style.background = bg;
    document.getElementById('previewCard2').style.background = bg;
  }

  if (bridge) {
    const active = bridge.isActive();
    const badge = document.getElementById('statusBadge');
    badge.textContent = active ? 'Vector Active' : 'Enable in Vector';
    badge.className = 'badge ' + (active ? 'on' : 'off');

    const sliderVal = bridge.getInt('ios27_glass_slider', 50);
    const slider = document.getElementById('glassSlider');
    slider.value = sliderVal;
    updatePreview(sliderVal);
    slider.addEventListener('input', (e) => {
      const v = parseInt(e.target.value, 10);
      updatePreview(v);
      bridge.setInt('ios27_glass_slider', v);
    });

    const binds = [
      ['swEnabled', 'ios27_enabled', true],
      ['swSquircle', 'ios27_squircle_icons', true],
      ['swChevron', 'ios27_hide_chevron', true],
      ['swPills', 'ios27_pill_actions', true],
      ['swRim', 'ios27_specular_rim', true],
    ];
    binds.forEach(([id, key, def]) => {
      const el = document.getElementById(id);
      el.checked = bridge.getBool(key, def);
      el.addEventListener('change', () => bridge.setBool(key, el.checked));
    });
  } else {
    updatePreview(50);
  }
</script>
</body>
</html>
    """.trimIndent()
}
