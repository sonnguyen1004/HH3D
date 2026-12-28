package com.example.data.web

import java.net.URI

/**
 * Notices when Google has accepted the sign-in but its page keeps spinning on the verification step.
 * [startSession] is Google's session before the user began, so an older sign-in is not mistaken for this one.
 */
class GoogleSignInWatch(private val startSession: String?, private val patienceMs: Long = 6_000) {

    private var stuckSince: Long? = null
    private var reported = false

    /** True once, when the finished verification page has stayed up for longer than the allowed time. */
    fun isStuck(url: String?, cookieHeader: String?, nowMs: Long): Boolean {
        val session = sessionOf(cookieHeader)
        val finished = session != null && session != startSession && isVerificationStep(url)
        if (reported || !finished) {
            stuckSince = null
            return false
        }
        val since = stuckSince ?: nowMs.also { stuckSince = it }
        reported = nowMs - since >= patienceMs
        return reported
    }

    companion object {
        const val GOOGLE_ACCOUNTS = "https://accounts.google.com/"

        fun sessionOf(cookieHeader: String?): String? = cookieHeader.orEmpty()
            .split(';')
            .map { it.trim() }
            .firstOrNull { it.startsWith("SID=") }
            ?.substringAfter('=')
            ?.takeIf { it.isNotBlank() }

        // Consent and account pages are left out: there the user may still be reading.
        private fun isVerificationStep(url: String?): Boolean {
            val uri = runCatching { URI(url.orEmpty()) }.getOrNull() ?: return false
            return uri.host.equals("accounts.google.com", ignoreCase = true) &&
                uri.path.orEmpty().contains("/signin/challenge/")
        }
    }
}
