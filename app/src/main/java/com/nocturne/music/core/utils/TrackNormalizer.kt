package com.nocturne.music.core.utils

import java.util.regex.Pattern

object TrackNormalizer {

    private val VIDEO_TAG_REGEX = Pattern.compile(
        """(?i)\s*[\(\[\{]\s*(?:official\s+(?:music\s+)?video|official\s+audio|audio|visualizer|lyric\s+video|lyrics|4k|hd|remastered|video\s+clip)\s*[\)\]\}]"""
    )

    private val FEAT_BRACKET_REGEX = Pattern.compile(
        """(?i)\s*[\(\[\{]\s*(?:feat|ft|featuring)\.?\s+[^)\]\}]+[\)\]\}]"""
    )

    private val FEAT_INLINE_REGEX = Pattern.compile(
        """(?i)\s+(?:feat|ft|featuring)\.?\s+.*$"""
    )

    private val TOPIC_SUFFIX_REGEX = Pattern.compile(
        """(?i)\s*-\s*topic\b"""
    )

    private val VEVO_SUFFIX_REGEX = Pattern.compile(
        """(?i)\bvevo\b"""
    )

    private val CLEAN_PUNCTUATION_REGEX = Pattern.compile(
        """[^\p{L}\p{N}\s]"""
    )

    private val WHITESPACE_REGEX = Pattern.compile(
        """\s+"""
    )

    /**
     * Normalizes a song title by stripping video tags, bracketed features, punctuation, and extra whitespace.
     */
    fun normalizeTitle(title: String): String {
        if (title.isBlank()) return ""
        var cleaned = title
        cleaned = VIDEO_TAG_REGEX.matcher(cleaned).replaceAll("")
        cleaned = FEAT_BRACKET_REGEX.matcher(cleaned).replaceAll("")
        cleaned = FEAT_INLINE_REGEX.matcher(cleaned).replaceAll("")
        cleaned = CLEAN_PUNCTUATION_REGEX.matcher(cleaned).replaceAll(" ")
        cleaned = WHITESPACE_REGEX.matcher(cleaned).replaceAll(" ").trim()
        return cleaned.lowercase()
    }

    /**
     * Normalizes an artist name by stripping "- Topic", "VEVO", feat variations, punctuation, and whitespace.
     */
    fun normalizeArtist(artist: String): String {
        if (artist.isBlank()) return ""
        var cleaned = artist
        cleaned = TOPIC_SUFFIX_REGEX.matcher(cleaned).replaceAll("")
        cleaned = VEVO_SUFFIX_REGEX.matcher(cleaned).replaceAll("")
        cleaned = FEAT_BRACKET_REGEX.matcher(cleaned).replaceAll("")
        cleaned = FEAT_INLINE_REGEX.matcher(cleaned).replaceAll("")
        cleaned = CLEAN_PUNCTUATION_REGEX.matcher(cleaned).replaceAll(" ")
        cleaned = WHITESPACE_REGEX.matcher(cleaned).replaceAll(" ").trim()
        return cleaned.lowercase()
    }

    /**
     * Creates a composite deduplication key for a track.
     */
    fun createTrackKey(title: String, artist: String): String {
        val normTitle = normalizeTitle(title).ifBlank { title.lowercase().trim() }
        val normArtist = normalizeArtist(artist).ifBlank { artist.lowercase().trim() }
        return "$normTitle::$normArtist"
    }

    private val TYPE_KEYWORDS = setOf("song", "video", "artist", "album", "single", "ep", "playlist")
    private val PLACEHOLDER_ARTISTS = setOf(
        "unknown", "unknown artist", "no artist", "song title", "local music", "youtube"
    )
    private val TRUNCATED_INITIALS_REGEX = Regex("""^(?:[A-Za-z]\.\s*){1,3}(?:[A-Za-z]\.?)?$|^[A-Za-z]\.?$|^[A-Za-z]{1,2}$""")
    // Do not split after an initial like "A. R. Rahman" / "Dr. Dre": only separators with leading
    // whitespace or bullet/pipe delimiters split subtitle segments.
    private val SUBTITLE_SPLIT_REGEX = Regex("""\s*[•·・|]\s*|\s+[\.\-\u2013\u2014]\s*""")
    private val DURATION_REGEX = Regex("""^\d{1,2}:\d{2}(?::\d{2})?$""")
    private val YEAR_REGEX = Regex("""^(?:19|20)\d{2}$""")
    private val VIEW_METADATA_REGEX = Regex(
        """(?i)^[\d,.]+\s*[kmb]?\s*(?:views?|plays?|subscribers?|listeners?|monthly listeners?)$"""
    )
    private val VIEW_METADATA_CONTAINS_REGEX = Regex(
        """(?i)[\d,.]+\s*[kmb]?\s*(?:views?|plays?|subscribers?|listeners?|monthly listeners?)"""
    )
    private val COUNT_BADGE_REGEX = Regex("""(?i)^[\d,.]+\s*[kmb]$""")
    private val AGO_REGEX = Regex(
        """(?i)^(?:\d+|an?)\s*(?:seconds?|minutes?|hours?|days?|weeks?|months?|years?|[smhdwy])\s+ago$"""
    )
    private val SUBTITLE_METADATA_HINT = Regex(
        """(?i)[•·・|]|\b(?:views?|plays?|subscribers?|listeners?)\b|\b\d+\s*(?:seconds?|minutes?|hours?|days?|weeks?|months?|years?)\s+ago\b|\b\d{1,2}:\d{2}\b"""
    )

    /**
     * True only when [token] is actually metadata noise (a bare duration/year/view count, or a
     * "1.2M views"/"3 days ago" shape). Real artist names are never rejected by naive substring
     * checks: "Coldplay" (play), "Chicago" (ago), "Playboi Carti" (play) and "311" are valid names.
     */
    fun isMetadataNoiseToken(token: String): Boolean {
        val lower = token.trim().lowercase()
        if (lower.isEmpty()) return true
        if (lower in TYPE_KEYWORDS) return true
        if (lower in PLACEHOLDER_ARTISTS) return true
        if (VIEW_METADATA_REGEX.matches(lower) || COUNT_BADGE_REGEX.matches(lower)) return true
        if (AGO_REGEX.matches(lower)) return true
        if (DURATION_REGEX.matches(lower) || YEAR_REGEX.matches(lower)) return true
        return false
    }

    private fun isViewMetadataPart(part: String): Boolean {
        val trimmed = part.trim()
        return VIEW_METADATA_REGEX.matches(trimmed) ||
            COUNT_BADGE_REGEX.matches(trimmed) ||
            AGO_REGEX.matches(trimmed) ||
            VIEW_METADATA_CONTAINS_REGEX.containsMatchIn(trimmed)
    }

    /**
     * Extracts clean artist name and views count from a raw subtitle string such as:
     * "Song • 1.2M views • The Weeknd" -> Pair("The Weeknd", 1200000L)
     * "song . Artist name . plays" -> Pair("Artist name", 0L)
     * Real artist names containing "play"/"view"/"ago" (Coldplay, Chicago, Playboi Carti) pass
     * through unchanged, and initials ("A. R. Rahman", "Dr. Dre") are not truncated.
     */
    fun parseSubtitleArtistAndViews(subtitle: String): Pair<String, Long> {
        if (subtitle.isBlank()) return Pair("", 0L)
        val parts = subtitle.split(SUBTITLE_SPLIT_REGEX).map { it.trim().trimEnd('.') }.filter { it.isNotBlank() }
        var cleanArtist = ""
        var parsedViews = 0L

        for (part in parts) {
            val lower = part.lowercase()
            if (lower in TYPE_KEYWORDS) {
                continue
            }
            if (isViewMetadataPart(part)) {
                val digits = Regex("""(?i)([\d,.]+)\s*([kmb])?""").find(part)
                if (digits != null && !YEAR_REGEX.matches(part.trim())) {
                    val numStr = digits.groupValues[1].replace(",", "")
                    val multiplier = digits.groupValues.getOrNull(2)?.lowercase()?.takeIf { it.isNotBlank() }
                    val baseNum = numStr.toDoubleOrNull() ?: 0.0
                    val value = when (multiplier) {
                        "k" -> (baseNum * 1_000L).toLong()
                        "m" -> (baseNum * 1_000_000L).toLong()
                        "b" -> (baseNum * 1_000_000_000L).toLong()
                        else -> baseNum.toLong()
                    }
                    if (value > parsedViews && (lower.contains("view") || lower.contains("play") || multiplier != null)) {
                        parsedViews = value
                    }
                }
                continue
            }
            if (isMetadataNoiseToken(part)) {
                continue
            }
            if (cleanArtist.isBlank()) {
                cleanArtist = part
            }
        }

        // Never leak raw metadata-only subtitles back as artist names.
        if (cleanArtist.isBlank() && !isMetadataNoiseToken(subtitle) && !subtitle.contains("•") && !subtitle.contains("·")) {
            cleanArtist = subtitle.trim()
        }
        return Pair(cleanArtist, parsedViews)
    }

    /**
     * True when [raw] is a placeholder, metadata noise, or a truncated initials fragment from the
     * old subtitle parser (e.g. "Unknown", "Local Music", "A", "A.R", "Dr", "S. P."). A non-weak
     * stored artist must never be overwritten by a fallback; weak rows can be repaired from an
     * authoritative source.
     */
    fun isWeakArtistName(raw: String?): Boolean {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return true
        val lower = trimmed.lowercase()
        if (lower in PLACEHOLDER_ARTISTS || lower in TYPE_KEYWORDS) return true
        if (isMetadataNoiseToken(trimmed)) return true
        if (TRUNCATED_INITIALS_REGEX.matches(trimmed)) return true
        return false
    }

    /**
     * Cleans a stored/search-result uploader without truncating already-clean artist names.
     * Metadata-shaped subtitles ("Artist • 1.2M views • Album") are parsed; clean names are
     * returned verbatim. Placeholder/noise tokens return an empty string so callers choose one
     * consistent fallback instead of persisting fabricated names.
     */
    fun cleanArtistSubtitle(raw: String?): String {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return ""
        if (isMetadataNoiseToken(trimmed)) return ""
        if (!SUBTITLE_METADATA_HINT.containsMatchIn(trimmed)) return trimmed
        val parsed = parseSubtitleArtistAndViews(trimmed).first.trim()
        if (parsed.isNotBlank() && !isMetadataNoiseToken(parsed)) return parsed
        return trimmed.takeUnless { isMetadataNoiseToken(it) }.orEmpty()
    }

    /**
     * Formats a raw view count into a concise human-readable string (e.g. 1.2M views).
     */
    fun formatViews(views: Long): String {
        if (views <= 0L) return ""
        return when {
            views >= 1_000_000_000L -> String.format(java.util.Locale.US, "%.1fB views", views / 1e9)
            views >= 1_000_000L -> String.format(java.util.Locale.US, "%.1fM views", views / 1e6)
            views >= 1_000L -> String.format(java.util.Locale.US, "%.1fK views", views / 1e3)
            else -> "$views views"
        }
    }
}
