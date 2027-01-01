package com.huddlz.app.data

import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

data class Huddl(
    val id: String,
    val title: String,
    val description: String?,
    val startsAt: Instant,
    val endsAt: Instant,
    val zone: ZoneId,
    val type: HuddlType,
    val address: String?,
    val imageUrl: String?,
    val status: HuddlStatus,
    val cancellationReason: String?,
    val attendance: Attendance,
    /** Present only for organizers and people going, while the huddl hasn't ended. */
    val joinLink: String?,
    val group: Group?,
) {
    /** The part of the address before its first comma, for cards too narrow for all of it. */
    val venue: String
        get() {
            val place = address?.substringBefore(',')?.trim()
                ?: return if (type == HuddlType.Online) "Online" else "Location to be announced"
            return if (type == HuddlType.Hybrid) "$place + online" else place
        }

    fun takesRsvps(now: Instant = Instant.now()): Boolean =
        (status == HuddlStatus.Upcoming || status == HuddlStatus.InProgress) && endsAt > now
}

data class Group(val id: String, val name: String, val slug: String)

@Serializable
enum class HuddlType(val label: String) {
    @SerialName("in_person") InPerson("In person"),
    @SerialName("virtual") Online("Online"),
    @SerialName("hybrid") Hybrid("Hybrid"),
}

@Serializable
enum class HuddlStatus {
    @SerialName("draft") Draft,
    @SerialName("upcoming") Upcoming,
    @SerialName("in_progress") InProgress,
    @SerialName("completed") Completed,
    @SerialName("cancelled") Cancelled,
}

@Serializable
enum class Attendance {
    @SerialName("none") None,
    @SerialName("confirmed") Going,
    @SerialName("waitlisted") Waitlisted,
}

enum class RsvpAction(val path: String) {
    Rsvp("rsvp"),
    JoinWaitlist("join_waitlist"),
    Cancel("cancel_rsvp"),
}

enum class DateFilter(val value: String, val label: String) {
    Upcoming("upcoming", "Any date"),
    ThisWeek("this_week", "This week"),
    ThisMonth("this_month", "This month"),
}

data class Search(
    val text: String = "",
    val dates: DateFilter = DateFilter.Upcoming,
    val type: HuddlType? = null,
)

/** `next` is the query of the API's link to the following page. */
data class HuddlPage(val huddlz: List<Huddl>, val next: String?)

@Serializable
data class User(val id: String, val email: String, val displayName: String? = null, val avatarUrl: String? = null)

@Serializable
data class SavedSession(val token: String, val user: User)

// What the JSON:API sends, before it becomes the types above.

@Serializable
internal data class HuddlDocument(val data: HuddlResource, val included: List<GroupResource> = emptyList()) {
    fun toHuddl() = data.toHuddl(included)
}

@Serializable
internal data class HuddlListDocument(
    val data: List<HuddlResource>,
    val included: List<GroupResource> = emptyList(),
    val links: Links = Links(),
) {
    @Serializable
    data class Links(val next: String? = null)

    fun toHuddlz() = data.map { it.toHuddl(included) }
}

@Serializable
internal data class GroupResource(val id: String, val attributes: Attributes) {
    @Serializable
    data class Attributes(val name: String, val slug: String)
}

@Serializable
internal data class HuddlResource(val id: String, val attributes: Attributes, val relationships: Relationships? = null) {
    @Serializable
    data class Attributes(
        val title: String,
        val description: String? = null,
        val startsAt: String,
        val endsAt: String,
        val timeZone: String,
        val eventType: HuddlType,
        val physicalLocation: String? = null,
        val imageUrl: String? = null,
        val status: HuddlStatus,
        val cancellationReason: String? = null,
        val attendanceState: Attendance? = null,
        val visibleVirtualLink: String? = null,
    )

    @Serializable
    data class Relationships(val group: ToOne? = null)

    @Serializable
    data class ToOne(val data: Identifier? = null)

    @Serializable
    data class Identifier(val id: String)

    fun toHuddl(groups: List<GroupResource>): Huddl {
        val host = groups.find { it.id == relationships?.group?.data?.id }
        return Huddl(
            id = id,
            title = attributes.title,
            description = attributes.description?.trim()?.ifEmpty { null },
            startsAt = Instant.parse(attributes.startsAt),
            endsAt = Instant.parse(attributes.endsAt),
            zone = runCatching { ZoneId.of(attributes.timeZone) }.getOrDefault(ZoneOffset.UTC),
            type = attributes.eventType,
            address = attributes.physicalLocation?.trim()?.ifEmpty { null },
            imageUrl = attributes.imageUrl,
            status = attributes.status,
            cancellationReason = attributes.cancellationReason?.trim()?.ifEmpty { null },
            attendance = attributes.attendanceState ?: Attendance.None,
            joinLink = attributes.visibleVirtualLink?.trim()?.takeIf { it.startsWith("https://") || it.startsWith("http://") },
            group = host?.let { Group(it.id, it.attributes.name, it.attributes.slug) },
        )
    }
}
