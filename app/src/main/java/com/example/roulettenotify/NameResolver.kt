package com.example.roulettenotify

/** 通知元のアプリ名から、画面に出す文字を決める。 */
object NameResolver {

    /**
     * 1) 置き換え表に「アプリ名=表示したい文字」があれば、それを使う
     * 2) なければ、アプリ名をそのまま使う
     * 長すぎる名前は12文字で切る。
     */
    fun resolve(appName: String, aliasTable: String): String {
        val name = appName.trim()
        val out = lookup(name, aliasTable) ?: name
        return out.ifBlank { "NOTICE" }.take(12)
    }

    private fun lookup(name: String, table: String): String? {
        for (line in table.lines()) {
            val i = line.indexOfFirst { it == '=' || it == '＝' }
            if (i <= 0) continue
            if (line.substring(0, i).trim() == name) {
                return line.substring(i + 1).trim()
            }
        }
        return null
    }
}
