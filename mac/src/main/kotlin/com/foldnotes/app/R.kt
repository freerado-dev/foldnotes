package com.foldnotes.app

/** Font files under the names Android gives them. */
object R {
    object font {
        const val hand_playwrite = 0; const val hand_caveat = 1; const val hand_patrick = 2; const val hand_indie = 3; const val hand_kalam = 4; const val hand_dancing = 5
        const val hand_sacramento = 6; const val hand_greatvibes = 7; const val hand_amatic = 8; const val hand_reenie = 9; const val hand_pangolin = 10; const val hand_marck = 11
    }
    private val names = listOf("playwrite", "caveat", "patrick", "indie", "kalam", "dancing", "sacramento", "greatvibes", "amatic", "reenie", "pangolin", "marck")
    fun file(id: Int) = "font/hand_${names[id]}.ttf"
}
