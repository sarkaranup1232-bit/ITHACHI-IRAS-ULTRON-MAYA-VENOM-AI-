package com.example.core

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Enriches grounded Google Search answers & queries into structured Visual Intel Cards
 * containing verified source links, key bullet takeaways, credibility badges, and
 * OpenGraph / preview imagery fetched safely on Dispatchers.IO.
 */
object SearchCardEnricher {

    private val client by lazy {
        OkHttpClient.Builder()
            .followRedirects(true)
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(6, TimeUnit.SECONDS)
            .build()
    }

    private val OG_IMAGE_REGEX = Regex(
        """<meta[^>]+(?:property|name)=["'](?:og:image|twitter:image|og:image:url)["'][^>]+content=["']([^"']+)["']""",
        RegexOption.IGNORE_CASE
    )
    private val OG_IMAGE_ALT_REGEX = Regex(
        """<meta[^>]+content=["']([^"']+)["'][^>]+(?:property|name)=["'](?:og:image|twitter:image|og:image:url)["']""",
        RegexOption.IGNORE_CASE
    )

    private val OFFICIAL_DOMAINS = setOf(
        "ff.garena.com", "garena.com", "google.com", "developer.android.com",
        "wikipedia.org", "en.wikipedia.org", "bbc.com", "reuters.com", "nasa.gov",
        "who.int", "apple.com", "microsoft.com", "github.com", "youtube.com"
    )

    fun looksLikeInfoSearchQuery(query: String): Boolean {
        val lower = query.lowercase()
        val keywords = listOf(
            "search", "google", "news", "price", "specs", "score", "match", "weather",
            "update", "release", "free fire", "who is", "what is", "how to", "latest",
            "খবর", "দাম", "সার্চ", "গুগল", "তথ্য", "আপডেট", "কীভাবে", "জানাও", "ছবি", "রেজাল্ট",
            "কিভাবে", "কে", "কোথায়", "কবে", "khabar", "taka", "price", "verify", "যাচাই"
        )
        return keywords.any { it in lower }
    }

    suspend fun buildIntelCards(
        query: String,
        aiReply: String,
        groundedLinks: List<GroundedChunkLink>
    ): List<SearchIntelCard> = withContext(Dispatchers.IO) {
        val bullets = extractConciseBullets(aiReply)
        val links = groundedLinks.distinctBy { it.url }.take(4).ifEmpty {
            listOf(
                GroundedChunkLink(
                    title = "Google Search: ${query.trim().take(48)}",
                    url = "https://www.google.com/search?q=${URLEncoder.encode(query.trim(), "UTF-8")}"
                )
            )
        }

        val deferred = links.mapIndexed { index, link ->
            async {
                val domain = extractDomain(link.url)
                val badge = classifyCredibility(domain)
                val resolvedImage = resolvePreviewImage(link.url, query)
                val cardBullets = if (index == 0) {
                    bullets.take(4)
                } else {
                    bullets.drop(index % bullets.size.coerceAtLeast(1)).take(3).ifEmpty { bullets.take(2) }
                }
                SearchIntelCard(
                    title = link.title.ifBlank { domain },
                    bullets = cardBullets,
                    imageUrl = resolvedImage,
                    sourceUrl = link.url,
                    sourceDomain = domain,
                    credibilityBadge = badge
                )
            }
        }
        deferred.awaitAll()
    }

    private fun extractConciseBullets(text: String): List<String> {
        val lines = text.split(Regex("[\n•]|(?<=[।.!?])\\s+"))
            .map { it.replace(Regex("^[-*\\d.)\\s]+"), "").trim() }
            .filter { it.length >= 14 && !it.startsWith("[ACTION") && !it.startsWith("[MOOD") }
        return lines.distinct().take(5).ifEmpty {
            listOf(text.trim().take(160))
        }
    }

    private fun extractDomain(url: String): String {
        return runCatching {
            Uri.parse(url).host?.removePrefix("www.").orEmpty().ifBlank { "google.com" }
        }.getOrDefault("google.com")
    }

    private fun classifyCredibility(domain: String): String {
        val lower = domain.lowercase()
        return when {
            OFFICIAL_DOMAINS.any { lower == it || lower.endsWith(".$it") } -> "VERIFIED SOURCE"
            lower.endsWith(".gov") || lower.endsWith(".edu") || lower.endsWith(".gov.bd") -> "OFFICIAL"
            else -> "WEB RESULT"
        }
    }

    private fun resolvePreviewImage(url: String, query: String): String? {
        if (!url.startsWith("http")) return null
        val lower = url.lowercase()
        if (!lower.contains("google.com/search")) {
            val og = fetchOpenGraphImage(url)
            if (!og.isNullOrBlank()) return og
        }
        // Real Wikipedia public summary API lookup for clean factual imagery when query matches encyclopedic topics
        return fetchWikipediaThumb(query)
    }

    private fun fetchOpenGraphImage(url: String): String? {
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val ctype = resp.header("Content-Type").orEmpty().lowercase()
                if (!ctype.contains("text/html")) return null
                val html = resp.body?.string()?.take(64_000).orEmpty()
                val match = OG_IMAGE_REGEX.find(html) ?: OG_IMAGE_ALT_REGEX.find(html)
                val img = match?.groupValues?.getOrNull(1)?.trim()
                if (img != null && img.startsWith("http")) img else null
            }
        }.getOrNull()
    }

    private fun fetchWikipediaThumb(query: String): String? {
        val topic = query.trim().replace(Regex("[^a-zA-Z0-9\\s]"), " ").trim()
        if (topic.length < 3) return null
        return runCatching {
            val encoded = URLEncoder.encode(topic.split(" ").take(3).joinToString("_"), "UTF-8")
            val req = Request.Builder()
                .url("https://en.wikipedia.org/api/rest_v1/page/summary/$encoded")
                .header("Accept", "application/json")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val json = org.json.JSONObject(resp.body?.string().orEmpty())
                val src = json.optJSONObject("thumbnail")?.optString("source").orEmpty()
                src.takeIf { it.startsWith("http") }
            }
        }.getOrNull()
    }
}
