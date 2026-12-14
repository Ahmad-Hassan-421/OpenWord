package com.openword.backend.services

/**
 * Clean hook invoked during permanent account deletion to remove user avatar objects
 * from Neon Object Storage once S3 client storage is initialized in Phase 3.
 */
object AvatarCleanupHook {
    @Volatile
    var deleteObjectByKey: ((String) -> Unit)? = null
}
