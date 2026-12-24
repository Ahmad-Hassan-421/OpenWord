package com.openword.app.core.course

import android.content.Context
import com.openword.app.core.model.EnrollmentDto
import com.openword.app.core.model.LessonDetailDto
import com.openword.app.core.model.LessonPackDto
import com.openword.app.core.network.ApiClient
import com.openword.app.core.network.OpenWordApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

private const val CHAPTERS_PER_PACK = 10
private const val PACKS_KEPT = 6
private const val COURSE_VERSION = 3

/** The first chapter of the pack that [chapterNumber] is in. */
fun packStart(chapterNumber: Int): Int = (chapterNumber - 1) / CHAPTERS_PER_PACK * CHAPTERS_PER_PACK + 1

/**
 * Lessons of ten chapters at a time. A pack is fetched once and then kept on the phone, so lessons open
 * without waiting and also without a connection.
 */
class LessonPacks(context: Context, private val api: OpenWordApi) {
    private val folder = File(context.filesDir, "lesson_packs")
    private val lock = Mutex()
    private var loadedFile: File? = null
    private var loadedLessons: List<LessonDetailDto> = emptyList()

    suspend fun lesson(enrollment: EnrollmentDto?, enrollmentId: String, chapter: Int, lesson: Int): LessonDetailDto {
        val fromPack = enrollment?.takeIf { it.id == enrollmentId }?.let { current ->
            try {
                lock.withLock { pack(current, packStart(chapter)) }
                    .find { it.chapterNumber == chapter && it.lessonNumber == lesson }
            } catch (stopped: CancellationException) {
                throw stopped
            } catch (_: Exception) {
                null
            }
        }
        return fromPack ?: api.getLessonDetail(enrollmentId, chapter, lesson)
    }

    /** Fetches the lessons around [enrollment]'s position ahead of time. Failing is fine, it is tried again. */
    suspend fun prepare(enrollment: EnrollmentDto) {
        val chapter = enrollment.currentChapterNumber
        // The next pack is already fetched while the learner is in the last two chapters of this one.
        for (start in setOf(packStart(chapter), packStart(chapter + 2))) {
            try {
                lock.withLock { if (!fileOf(enrollment, start).exists()) download(enrollment, start) }
            } catch (stopped: CancellationException) {
                throw stopped
            } catch (_: Exception) {
                return
            }
        }
    }

    private suspend fun pack(enrollment: EnrollmentDto, start: Int): List<LessonDetailDto> {
        val file = fileOf(enrollment, start)
        if (file == loadedFile) return loadedLessons
        if (!file.exists()) download(enrollment, start)
        val lessons = withContext(Dispatchers.Default) {
            runCatching {
                val json = GZIPInputStream(file.inputStream()).bufferedReader().use { it.readText() }
                ApiClient.json.decodeFromString<LessonPackDto>(json).lessons
            }.onFailure { file.delete() }.getOrThrow()
        }
        file.setLastModified(System.currentTimeMillis())
        loadedFile = file
        loadedLessons = lessons
        return lessons
    }

    private suspend fun download(enrollment: EnrollmentDto, start: Int) {
        val body = api.getLessonPack(enrollment.id, start)
        withContext(Dispatchers.IO) {
            folder.mkdirs()
            val unfinished = File(folder, "download.tmp")
            body.byteStream().use { input -> GZIPOutputStream(unfinished.outputStream()).use { input.copyTo(it) } }
            unfinished.renameTo(fileOf(enrollment, start))
            folder.listFiles().orEmpty().sortedByDescending { it.lastModified() }.drop(PACKS_KEPT).forEach { it.delete() }
        }
    }

    private fun fileOf(enrollment: EnrollmentDto, start: Int) =
        File(folder, "v${COURSE_VERSION}_${enrollment.id}_${enrollment.difficulty}_$start.json.gz")
}
