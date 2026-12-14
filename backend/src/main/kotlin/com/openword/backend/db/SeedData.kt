package com.openword.backend.db

import org.jetbrains.exposed.sql.insertIgnore
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.update
import org.slf4j.LoggerFactory

data class LanguageSeed(
    val code: String,
    val name: String,
    val nativeName: String,
    val isRtl: Boolean,
    val ttsLocale: String,
    val description: String,
)

object SeedData {
    private val logger = LoggerFactory.getLogger(SeedData::class.java)

    val supportedLanguages = listOf(
        LanguageSeed(
            code = "en",
            name = "English",
            nativeName = "English",
            isRtl = false,
            ttsLocale = "en-US",
            description = "Master global business, conversation, idioms, and executive fluency in English.",
        ),
        LanguageSeed(
            code = "es",
            name = "Spanish",
            nativeName = "Español",
            isRtl = false,
            ttsLocale = "es-ES",
            description = "Build natural fluency across Latin American and European Spanish expressions and tenses.",
        ),
        LanguageSeed(
            code = "fr",
            name = "French",
            nativeName = "Français",
            isRtl = false,
            ttsLocale = "fr-FR",
            description = "Explore French pronunciation, everyday dialogue, literature, and nuanced grammar.",
        ),
        LanguageSeed(
            code = "ja",
            name = "Japanese",
            nativeName = "日本語",
            isRtl = false,
            ttsLocale = "ja-JP",
            description = "Learn Hiragana, Katakana, Kanji, honorifics (Keigo), and authentic Japanese speech.",
        ),
        LanguageSeed(
            code = "de",
            name = "German",
            nativeName = "Deutsch",
            isRtl = false,
            ttsLocale = "de-DE",
            description = "Conquer German grammatical cases, compound vocabulary, and precise everyday speaking.",
        ),
        LanguageSeed(
            code = "ko",
            name = "Korean",
            nativeName = "한국어",
            isRtl = false,
            ttsLocale = "ko-KR",
            description = "Master Hangul, speech levels, particles, and modern conversational Korean.",
        ),
        LanguageSeed(
            code = "it",
            name = "Italian",
            nativeName = "Italiano",
            isRtl = false,
            ttsLocale = "it-IT",
            description = "Speak expressive Italian with melodic phrasing, verb mastery, and cultural idioms.",
        ),
        LanguageSeed(
            code = "zh",
            name = "Mandarin Chinese",
            nativeName = "中文 (普通话)",
            isRtl = false,
            ttsLocale = "zh-CN",
            description = "Build tone accuracy, Pinyin fluency, Hanzi recognition, and conversational Mandarin.",
        ),
        LanguageSeed(
            code = "pt",
            name = "Portuguese",
            nativeName = "Português",
            isRtl = false,
            ttsLocale = "pt-BR",
            description = "Develop rhythmic Portuguese fluency for travel, work, and Lusophone culture.",
        ),
        LanguageSeed(
            code = "ur",
            name = "Urdu",
            nativeName = "اردو",
            isRtl = true,
            ttsLocale = "ur-PK",
            description = "Learn Nastaliq/Naskh script, respectful registers (Aap/Tum), poetry, and Urdu conversation.",
        ),
    )

    fun seedLanguages() {
        var inserted = 0
        supportedLanguages.forEach { lang ->
            val exists = LanguagesTable
                .selectAll()
                .where { LanguagesTable.code eq lang.code }
                .count() > 0

            if (!exists) {
                LanguagesTable.insertIgnore {
                    it[code] = lang.code
                    it[name] = lang.name
                    it[nativeName] = lang.nativeName
                    it[isRtl] = lang.isRtl
                    it[ttsLocale] = lang.ttsLocale
                    it[description] = lang.description
                }
                inserted++
            } else {
                LanguagesTable.update({ LanguagesTable.code eq lang.code }) {
                    it[name] = lang.name
                    it[nativeName] = lang.nativeName
                    it[isRtl] = lang.isRtl
                    it[ttsLocale] = lang.ttsLocale
                    it[description] = lang.description
                }
            }
        }
        logger.info("Language catalog verified (10 supported languages, {} newly seeded).", inserted)
    }
}
