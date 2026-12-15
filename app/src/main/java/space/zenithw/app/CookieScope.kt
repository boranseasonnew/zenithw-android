package space.zenithw.app

import java.net.URI
import java.util.Locale

internal object CookieScope {
    private fun host(value: String): String =
        value.trim().trim('.').lowercase(Locale.ROOT)

    private fun under(value: String, domain: String): Boolean =
        domain.isNotEmpty() && (value == domain || value.endsWith(".$domain"))

    private fun youtube(value: String): Boolean =
        under(value, "youtube.com") || value == "youtu.be"

    fun matches(url: String, domains: Collection<String>): Boolean {
        val target = runCatching { URI(url).host }.getOrNull()?.let(::host) ?: return false
        return domains.any {
            val domain = host(it)
            under(target, domain) || (youtube(target) && youtube(domain))
        }
    }
}
