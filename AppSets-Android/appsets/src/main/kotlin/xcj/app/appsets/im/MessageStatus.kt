package xcj.app.appsets.im

/**
 * Delivery state of a message persisted in the local database.
 *
 * The database is the source of truth for messages: a message is written before it
 * is handed to the broker, so an interrupted connection or a process kill cannot
 * lose it. [SENDING] and [FAILED] rows form the outbox that is retried once the IM
 * connection is available again.
 */
object MessageStatus {
    /** Written locally, not confirmed by the broker yet. */
    const val SENDING = "sending"

    /** Delivered to the broker (or received from it). */
    const val SENT = "sent"

    /** Delivery failed; kept locally and retried later. */
    const val FAILED = "failed"
}
