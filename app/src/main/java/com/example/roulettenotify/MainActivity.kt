package com.example.roulettenotify

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.InputType
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast

/** 設定画面。ぜんぶ文字と標準部品だけで組み立てています（レイアウトXMLなし）。 */
class MainActivity : Activity() {

    private val REQ_NOTIF = 1
    private val REQ_SOUND = 2

    private lateinit var prefs: Prefs
    private lateinit var tvStatus: TextView
    private lateinit var tvApps: TextView
    private lateinit var tvSound: TextView
    private lateinit var etAliases: EditText
    private lateinit var spSound: Spinner
    private lateinit var sbVol: SeekBar
    private lateinit var etSeconds: EditText
    private lateinit var etTest: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(32))
        }
        setContentView(ScrollView(this).apply { addView(root) })

        // ---- 1. 準備 ----
        root.addView(heading("1. 準備（3つの許可）"))
        tvStatus = label("")
        root.addView(tvStatus)
        root.addView(button("① 通知へのアクセスを許可") {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        })
        root.addView(button("② 通知の送信を許可") {
            if (Build.VERSION.SDK_INT >= 33) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQ_NOTIF)
            } else {
                toast("この端末では操作は不要です")
            }
        })
        root.addView(button("③ フルスクリーン通知を許可") {
            if (Build.VERSION.SDK_INT >= 34) {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                        Uri.parse("package:$packageName")
                    )
                )
            } else {
                toast("この端末では操作は不要です")
            }
        })

        // ---- 2. 対象アプリ ----
        root.addView(heading("2. ルーレットを出すアプリ"))
        tvApps = label("")
        root.addView(tvApps)
        root.addView(button("対象アプリを選ぶ") { chooseApps() })

        // ---- 3. 表示名の置き換え ----
        root.addView(heading("3. 表示名の置き換え（任意）"))
        root.addView(label("通知元のアプリ名がそのまま表示されます。変えたいときだけ「アプリ名=表示したい文字」を1行ずつ書いてください。"))
        etAliases = EditText(this).apply {
            hint = "LINE=ORDER\n電話=CALL"
            setText(prefs.aliases)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 4
            gravity = android.view.Gravity.TOP
        }
        root.addView(etAliases)

        // ---- 5. 音 ----
        root.addView(heading("4. 音"))
        spSound = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@MainActivity,
                android.R.layout.simple_spinner_dropdown_item,
                listOf("なし", "ピビッ音（アプリが作る）", "音声ファイル（自分で選ぶ）")
            )
            setSelection(prefs.soundMode)
        }
        root.addView(spSound)
        root.addView(label("音量"))
        sbVol = SeekBar(this).apply {
            max = 100
            progress = prefs.volume
        }
        root.addView(sbVol)
        tvSound = label("")
        root.addView(tvSound)
        root.addView(button("音声ファイルを選ぶ") {
            val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "audio/*"
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
            }
            startActivityForResult(i, REQ_SOUND)
        })

        // ---- 6. 表示時間 ----
        root.addView(heading("5. 表示しておく秒数"))
        etSeconds = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(prefs.seconds.toString())
        }
        root.addView(etSeconds)

        // ---- 7. テスト ----
        root.addView(heading("6. テスト"))
        etTest = EditText(this).apply {
            setText("LINE")
            hint = "テストに使うアプリ名"
        }
        root.addView(etTest)
        root.addView(button("今すぐ表示して確かめる") {
            save()
            val text = NameResolver.resolve(etTest.text.toString(), prefs.aliases)
            startActivity(Intent(this, RouletteActivity::class.java).putExtra(RouletteActivity.EXTRA_TEXT, text))
        })
        root.addView(button("ロック画面で確かめる（10秒後）") {
            save()
            val text = NameResolver.resolve(etTest.text.toString(), prefs.aliases)
            toast("10秒以内に、電源ボタンで画面をロックしてください")
            val ctx = applicationContext
            Handler(Looper.getMainLooper()).postDelayed({ showRouletteNotification(ctx, text) }, 10000)
        })

        root.addView(button("設定を保存") {
            save()
            toast("保存しました")
        })

        refreshApps()
        refreshSoundName()
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
    }

    override fun onPause() {
        save()
        super.onPause()
    }

    // ---------------------------------------------------------------- 保存・表示更新

    private fun save() {
        prefs.aliases = etAliases.text.toString()
        prefs.seconds = (etSeconds.text.toString().toIntOrNull() ?: 6).coerceIn(2, 60)
        prefs.soundMode = spSound.selectedItemPosition
        prefs.volume = sbVol.progress
    }

    private fun refreshStatus() {
        val nm = getSystemService(NotificationManager::class.java)
        val listener = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")
            ?.contains(packageName) == true
        val post = Build.VERSION.SDK_INT < 33 ||
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        val fsi = Build.VERSION.SDK_INT < 34 || nm.canUseFullScreenIntent()
        tvStatus.text = "通知へのアクセス：${mark(listener)}\n" +
            "通知の送信：${mark(post)}\n" +
            "フルスクリーン通知：${mark(fsi)}"
    }

    private fun mark(ok: Boolean) = if (ok) "✅ 許可済み" else "⚠ 未許可"

    private fun refreshApps() {
        val pm = packageManager
        val names = prefs.packages.map {
            try {
                pm.getApplicationLabel(pm.getApplicationInfo(it, 0)).toString()
            } catch (e: Exception) {
                it
            }
        }
        tvApps.text = if (names.isEmpty()) "未選択（このままでは何も表示されません）" else "選択中：" + names.joinToString("、")
    }

    private fun refreshSoundName() {
        val uri = prefs.soundUri
        tvSound.text = if (uri.isEmpty()) "音声ファイル：未選択" else "音声ファイル：" + Uri.parse(uri).lastPathSegment
    }

    // ---------------------------------------------------------------- 対象アプリの選択

    private fun chooseApps() {
        val pm = packageManager
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        @Suppress("DEPRECATION")
        val apps = pm.queryIntentActivities(launcher, 0)
            .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
            .distinctBy { it.first }
            .filter { it.first != packageName }
            .sortedBy { it.second.lowercase() }
        val selected = prefs.packages
        val checked = BooleanArray(apps.size) { apps[it].first in selected }
        AlertDialog.Builder(this)
            .setTitle("ルーレットを出すアプリ")
            .setMultiChoiceItems(apps.map { it.second }.toTypedArray(), checked) { _, i, c ->
                checked[i] = c
            }
            .setPositiveButton("OK") { _, _ ->
                val listed = apps.map { it.first }.toSet()
                val keep = selected.filter { it !in listed }          // 一覧に出ないアプリの設定は残す
                val now = apps.indices.filter { checked[it] }.map { apps[it].first }
                prefs.packages = (keep + now).toSet()
                refreshApps()
            }
            .setNegativeButton("キャンセル", null)
            .show()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_SOUND && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (e: Exception) {
                // 保存できない場所のファイルでも、今回の起動中は使える
            }
            prefs.soundUri = uri.toString()
            refreshSoundName()
        }
    }

    // ---------------------------------------------------------------- 部品づくりの小道具

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun heading(t: String) = TextView(this).apply {
        text = t
        textSize = 18f
        setTypeface(null, Typeface.BOLD)
        setPadding(0, dp(24), 0, dp(4))
    }

    private fun label(t: String) = TextView(this).apply {
        text = t
        textSize = 14f
        setPadding(0, dp(4), 0, dp(4))
    }

    private fun button(t: String, onClick: () -> Unit) = Button(this).apply {
        text = t
        isAllCaps = false
        setOnClickListener { onClick() }
    }

    private fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_LONG).show()
}
