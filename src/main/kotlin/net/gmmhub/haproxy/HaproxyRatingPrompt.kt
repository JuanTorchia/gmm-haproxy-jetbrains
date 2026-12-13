package net.gmmhub.haproxy

import com.intellij.ide.BrowserUtil
import com.intellij.notification.Notification
import com.intellij.notification.NotificationAction
import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.openapi.components.BaseState
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.SimplePersistentStateComponent
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage
import com.intellij.openapi.components.service
import com.intellij.openapi.project.Project
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

class RatingPromptState : BaseState() {
    var firstUseAt by property(0L)
    var lastUseDay by string()
    var useDays by property(0)
    var promptCount by property(0)
    var snoozedUntil by property(0L)
    var done by property(false)
}

/** Counts days with a validated HAProxy file and, rarely, asks for a rating or a GitHub star. */
@Service(Service.Level.APP)
@State(name = "HaproxyRatingPrompt", storages = [Storage("haproxy.xml")])
class HaproxyRatingPrompt : SimplePersistentStateComponent<RatingPromptState>(RatingPromptState()) {
    private val sessionStartedAt = Instant.now()
    private var isFirstSession: Boolean? = null
    private var promptedThisSession = false

    @Synchronized
    fun onFileValidated(project: Project) {
        val now = Instant.now()
        if (isFirstSession == null) isFirstSession = state.firstUseAt == 0L
        val updated = RatingPromptPolicy.recordUse(current(), now, LocalDate.now())
        store(updated)
        val sessionAge = Duration.between(sessionStartedAt, now)
        if (!RatingPromptPolicy.shouldPrompt(updated, isFirstSession == true, promptedThisSession, sessionAge, now)) return
        promptedThisSession = true
        show(project)
    }

    private fun show(project: Project) {
        var answered = false
        val notification = NotificationGroupManager.getInstance().getNotificationGroup(NOTIFICATION_GROUP)
            .createNotification(
                "Is HAProxy Language Support useful to you? A rating or a GitHub star helps other developers find it.",
                NotificationType.INFORMATION,
            )
        fun answer(answer: RatingAnswer, notification: Notification, url: String? = null) {
            answered = true
            answer(answer)
            notification.expire()
            url?.let(BrowserUtil::browse)
        }
        notification
            .addAction(NotificationAction.createSimple("Rate") { answer(RatingAnswer.RATE, notification, HaproxyLinks.REVIEWS) })
            .addAction(NotificationAction.createSimple("Star on GitHub") { answer(RatingAnswer.STAR, notification, HaproxyLinks.REPOSITORY) })
            .addAction(NotificationAction.createSimple("Later") { answer(RatingAnswer.LATER, notification) })
            .addAction(NotificationAction.createSimple("Don't ask again") { answer(RatingAnswer.NEVER, notification) })
            .whenExpired { if (!answered) answer(RatingAnswer.DISMISSED) }
        notification.notify(project)
    }

    @Synchronized
    fun answer(answer: RatingAnswer) {
        store(RatingPromptPolicy.applyAnswer(current(), answer, Instant.now()))
    }

    private fun current() = RatingState(
        firstUseAt = state.firstUseAt.takeIf { it > 0 }?.let(Instant::ofEpochMilli),
        lastUseDay = state.lastUseDay?.let(LocalDate::parse),
        useDays = state.useDays,
        promptCount = state.promptCount,
        snoozedUntil = state.snoozedUntil.takeIf { it > 0 }?.let(Instant::ofEpochMilli),
        done = state.done,
    )

    private fun store(value: RatingState) {
        state.firstUseAt = value.firstUseAt?.toEpochMilli() ?: 0L
        state.lastUseDay = value.lastUseDay?.toString()
        state.useDays = value.useDays
        state.promptCount = value.promptCount
        state.snoozedUntil = value.snoozedUntil?.toEpochMilli() ?: 0L
        state.done = value.done
    }

    companion object {
        const val NOTIFICATION_GROUP = "HAProxy Language Support"

        fun getInstance(): HaproxyRatingPrompt = service()
    }
}

internal object HaproxyLinks {
    const val REPOSITORY = "https://github.com/JuanTorchia/gmm-haproxy-jetbrains"
    const val NEW_ISSUE = "$REPOSITORY/issues/new/choose"
    const val DISCUSSIONS = "$REPOSITORY/discussions"
    const val REVIEWS = "https://plugins.jetbrains.com/plugin/35273-haproxy-language-support/reviews"
}
