package deusyomi.novel.source

import eu.kanade.tachiyomi.source.model.SChapter

/**
 * A source whose chapters are text. DeusYomi has its own copy of this interface and hands it to the extensions, so depend
 * on this module with `compileOnly`: an extension bundling it isn't recognised as a novel source.
 */
interface NovelSource {
    /** The text of the chapter, as an HTML fragment. */
    suspend fun getChapterText(chapter: SChapter): String
}
