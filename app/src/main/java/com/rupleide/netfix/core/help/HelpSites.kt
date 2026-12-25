package com.rupleide.netfix.core.help

import android.content.SharedPreferences
import com.rupleide.netfix.core.dpibypass.SiteArgs
import com.rupleide.netfix.core.dpibypass.SiteList
import com.rupleide.netfix.core.dpibypass.SiteMode

object HelpSites {
    private const val YOUTUBE = "youtube.com"
    private const val YOUTUBE_VIDEO = "googlevideo.com"

    fun youtubeLeftOut(prefs: SharedPreferences): SiteMode? =
        if (SiteList.leavesOutYoutube(prefs)) SiteList.mode(prefs) else null

    fun text(mode: SiteMode): String =
        if (mode == SiteMode.Only) "YouTube нет в списке сайтов, поэтому обход его не трогает"
        else "YouTube стоит в списке сайтов без обхода"

    fun withYoutube(mode: SiteMode, sites: List<String>): List<String>? = when (mode) {
        SiteMode.Only -> if (sites.size >= SiteList.MAX_SITES) null else sites + YOUTUBE
        SiteMode.Skip -> sites.filterNot { YOUTUBE_VIDEO in SiteArgs.withCompanions(listOf(it)) }
        SiteMode.Add -> sites
    }

    fun explain(score: HelpScore, leftOut: SiteMode?): HelpScore =
        if (score.success || leftOut == null) score else score.copy(text = text(leftOut), problem = null)
}
