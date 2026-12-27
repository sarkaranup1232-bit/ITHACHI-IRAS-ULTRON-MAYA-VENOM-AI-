package com.example.core

import java.util.UUID

/**
 * Structured Google Search / Research card rendered in Comms Console & HUD
 * featuring optional real preview thumbnail, crisp bullet points, and verified source link.
 */
data class SearchIntelCard(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val bullets: List<String>,
    val imageUrl: String? = null,
    val sourceUrl: String,
    val sourceDomain: String,
    val credibilityBadge: String = "WEB SOURCE"
)

data class GroundedChunkLink(
    val title: String,
    val url: String
)
