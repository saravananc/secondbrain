package com.secondbrain.app.domain.classify

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShareUriGuardTest {
  @Test
  fun `allows external content URIs and rejects file or own-package URIs`() {
    assertTrue(
      ShareUriGuard.isSafeExternalContentUri(
        scheme = "content",
        authority = "com.android.providers.media.documents",
        appPackageName = "com.secondbrain.app",
      ),
    )
    assertFalse(
      ShareUriGuard.isSafeExternalContentUri(
        scheme = "file",
        authority = null,
        appPackageName = "com.secondbrain.app",
      ),
    )
    assertFalse(
      ShareUriGuard.isSafeExternalContentUri(
        scheme = "content",
        authority = "com.secondbrain.app.fileprovider",
        appPackageName = "com.secondbrain.app",
      ),
    )
  }

  @Test
  fun `allows only http and https schemes for external link opening`() {
    assertTrue(ShareUriGuard.isSafeWebUrl("https"))
    assertTrue(ShareUriGuard.isSafeWebUrl("http"))
    assertFalse(ShareUriGuard.isSafeWebUrl("file"))
    assertFalse(ShareUriGuard.isSafeWebUrl("intent"))
    assertFalse(ShareUriGuard.isSafeWebUrl(null))
  }
}
