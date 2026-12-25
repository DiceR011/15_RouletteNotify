package com.example.roulettenotify

import android.content.Context

/** 設定の保存場所（SharedPreferences を読みやすく包んだもの） */
class Prefs(context: Context) {
    private val sp = context.applicationContext
        .getSharedPreferences("roulette_notify", Context.MODE_PRIVATE)

    /** ルーレットを出す対象アプリ（パッケージ名の集合） */
    var packages: Set<String>
        get() = sp.getStringSet("packages", emptySet())?.toSet() ?: emptySet()
        set(v) {
            sp.edit().putStringSet("packages", HashSet(v)).apply()
        }

    /** 表示名の置き換え表（1行に「アプリ名=表示したい文字」） */
    var aliases: String
        get() = sp.getString("aliases", "") ?: ""
        set(v) {
            sp.edit().putString("aliases", v).apply()
        }

    /** 音： 0 = なし / 1 = ピビッ音 / 2 = 音声ファイル */
    var soundMode: Int
        get() = sp.getInt("soundMode", 1)
        set(v) {
            sp.edit().putInt("soundMode", v).apply()
        }

    /** 音量 0〜100 */
    var volume: Int
        get() = sp.getInt("volume", 60)
        set(v) {
            sp.edit().putInt("volume", v).apply()
        }

    /** 音声ファイルの場所（content:// の文字列） */
    var soundUri: String
        get() = sp.getString("soundUri", "") ?: ""
        set(v) {
            sp.edit().putString("soundUri", v).apply()
        }

    /** 画面に表示しておく秒数 */
    var seconds: Int
        get() = sp.getInt("seconds", 6)
        set(v) {
            sp.edit().putInt("seconds", v).apply()
        }
}
