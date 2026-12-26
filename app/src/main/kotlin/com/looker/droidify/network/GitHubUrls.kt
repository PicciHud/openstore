package com.looker.droidify.network

import java.net.URI

/**
 * Hosts that may serve OpenStore's own metadata and APKs: the GitHub API and its CDNs.
 * A self-update download URL is accepted only from these hosts, and always over HTTPS.
 */
private val GITHUB_HOSTS = setOf(
    "api.github.com",
    "github.com",
    "codeload.github.com",
    "objects.githubusercontent.com",
)

private const val GITHUB_USERCONTENT_SUFFIX = ".githubusercontent.com"

/** True when [host] is a GitHub host (exact match or a `*.githubusercontent.com` subdomain). */
internal fun isGitHubHost(host: String?): Boolean {
    if (host == null) return false
    val h = host.lowercase()
    return h in GITHUB_HOSTS || h.endsWith(GITHUB_USERCONTENT_SUFFIX)
}

/**
 * True only for an HTTPS URL on a GitHub host — the only URLs a self-update download may use.
 * Anything else (plain HTTP, another host, a malformed URL) is rejected.
 */
fun isTrustedSelfUpdateUrl(url: String): Boolean = try {
    val uri = URI(url)
    uri.scheme?.lowercase() == "https" && isGitHubHost(uri.host)
} catch (e: Exception) {
    false
}
