package space.zenithw.app

internal object MetadataSnapshotPolicy {
    const val PREVIEW_TTL_MS = 5 * 60_000L
    private const val UNKNOWN_LINK_TTL_MS = 90_000L
    private const val EXPIRY_MARGIN_SECONDS = 30L

    enum class Miss {
        NOT_CACHED, EVICTED, OPTIONS_CHANGED, SESSION_CHANGED, ENGINE_CHANGED, PREVIEW_EXPIRED,
        UNKNOWN_LINK_AGE, LINK_EXPIRING, COLLECTION, LIVE, TOO_LARGE, UNAVAILABLE,
        TRANSFER_REJECTED, PLAYLIST, CUSTOM_COMMAND,
    }

    fun staleReason(ageMillis: Long, linkExpirySeconds: Long, nowSeconds: Long): Miss? = when {
        ageMillis !in 0 until PREVIEW_TTL_MS -> Miss.PREVIEW_EXPIRED
        linkExpirySeconds == 0L && ageMillis >= UNKNOWN_LINK_TTL_MS -> Miss.UNKNOWN_LINK_AGE
        linkExpirySeconds != 0L && linkExpirySeconds - nowSeconds <= EXPIRY_MARGIN_SECONDS -> Miss.LINK_EXPIRING
        else -> null
    }

    fun fresh(ageMillis: Long, linkExpirySeconds: Long, nowSeconds: Long): Boolean =
        staleReason(ageMillis, linkExpirySeconds, nowSeconds) == null

    // These fields affect extraction. Language/format selection happens later against
    // the complete set of formats and captions already contained in the snapshot.
    data class ExtractionOptions(
        val proxy: String,
        val networkMode: String,
        val userAgent: String,
        val includeTranslatedSubtitles: Boolean,
    )

    fun extractionOptions(options: DownloadOptions) = ExtractionOptions(
        options.proxy, options.networkMode, options.userAgent, options.autoSubtitles,
    )
}
