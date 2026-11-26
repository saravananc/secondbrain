package com.secondbrain.app.domain.classify

object ShareUriGuard {
  fun isSafeExternalContentUri(
    scheme: String?,
    authority: String?,
    appPackageName: String,
  ): Boolean {
    if (!scheme.equals("content", ignoreCase = true)) return false
    val auth = authority?.trim().orEmpty()
    if (auth.isEmpty()) return false
    if (auth == appPackageName || auth.startsWith("$appPackageName.")) return false
    return true
  }

  fun isSafeWebUrl(scheme: String?): Boolean =
    scheme?.lowercase() in setOf("http", "https")
}
