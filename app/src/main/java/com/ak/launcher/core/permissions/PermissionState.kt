package com.ak.launcher.core.permissions

/**
 * Represents optional device-capability access so ak luncher always remains functional
 * even if the user declines a runtime permission or special system access.
 */
enum class OptionalAccessStatus {
    NOT_REQUESTED,
    GRANTED,
    DENIED_FALLBACK,
}
