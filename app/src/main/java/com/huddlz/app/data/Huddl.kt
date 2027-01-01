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
    val organizedByMe: Boolean,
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

data class Group(
    val id: String,
    val name: String,
    val slug: String,
    val description: String? = null,
    val location: String? = null,
    val imageUrl: String? = null,
    val ownedByMe: Boolean = false,
)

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
    val place: Place? = null,
    val miles: Int = 25,
)

/** Somewhere to look for huddlz near. */
data class Place(val name: String, val latitude: Double, val longitude: Double)

/** `next` is the query of the API's link to the following page. */
data class Page<T>(val items: List<T>, val next: String?)

enum class Membership { None, Member, Owner }

/** Someone with a spot, or waiting for one. */
data class Attendee(val id: String, val name: String, val pictureUrl: String?, val waitlisted: Boolean)

/** Word from the organizers to people going. */
data class HuddlUpdate(val id: String, val author: String, val body: String, val sentAt: Instant)

data class BlockedPerson(val id: String, val name: String)

/** What a report or a block is about: whoever organizes a huddl, or owns a group. */
sealed interface Subject {
    val id: String

    data class Organizer(override val id: String) : Subject
    data class GroupOwner(override val id: String) : Subject
}

enum class ReportReason(val value: String, val label: String, val detail: String) {
    Spam("spam", "Spam or advertising", "Promotions, coin listings, affiliate links, fake huddlz."),
    Other("other", "Other", "Anything else huddlz staff should look at."),
}

@Serializable
data class User(val id: String, val email: String, val displayName: String? = null, val avatarUrl: String? = null)

@Serializable
data class SavedSession(val token: String, val user: User)

// What the JSON:API sends, before it becomes the types above.

@Serializable
internal data class Links(val next: String? = null)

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
    fun toHuddlz() = data.map { it.toHuddl(included) }
}

@Serializable
internal data class GroupDocument(val data: GroupResource)

@Serializable
internal data class GroupListDocument(val data: List<GroupResource>, val links: Links = Links())

@Serializable
internal data class GroupResource(val id: String, val attributes: Attributes) {
    @Serializable
    data class Attributes(
        val name: String,
        val slug: String,
        val description: String? = null,
        val location: String? = null,
        val imageUrl: String? = null,
        val ownedByMe: Boolean? = null,
    )

    fun toGroup() = Group(
        id, attributes.name, attributes.slug, attributes.description.orNull(), attributes.location.orNull(),
        attributes.imageUrl, attributes.ownedByMe == true,
    )
}

/** A list of things the app needs only the ids, or the ids and attributes, of. */
@Serializable
internal data class ListDocument<A>(val data: List<Resource<A>>)

@Serializable
internal data class Resource<A>(val id: String, val attributes: A)

@Serializable
internal class NoAttributes

@Serializable
internal data class AttendeeAttributes(val displayName: String? = null, val pictureUrl: String? = null, val waitlistedAt: String? = null)

@Serializable
internal data class UpdateAttributes(val authorName: String? = null, val body: String, val sentAt: String)

@Serializable
internal data class BlockAttributes(val blockedUserName: String? = null)

@Serializable
internal data class HuddlResource(val id: String, val attributes: Attributes, val relationships: Relationships? = null) {
    @Serializable
    data class Attributes(
        val title: String,
        val description: String? = null,
        val startsAt: String,
        val endsAt: String,
        val timeZone: String,
        // The defaults stand in for kinds the server adds after this version of the app.
        val eventType: HuddlType = HuddlType.InPerson,
        val physicalLocation: String? = null,
        val imageUrl: String? = null,
        val status: HuddlStatus = HuddlStatus.Upcoming,
        val cancellationReason: String? = null,
        val attendanceState: Attendance? = null,
        val organizedByMe: Boolean? = null,
        val visibleVirtualLink: String? = null,
    )

    @Serializable
    data class Relationships(val group: ToOne? = null)

    @Serializable
    data class ToOne(val data: Identifier? = null)

    @Serializable
    data class Identifier(val id: String)

    fun toHuddl(groups: List<GroupResource>) = Huddl(
        id = id,
        title = attributes.title,
        description = attributes.description.orNull(),
        startsAt = Instant.parse(attributes.startsAt),
        endsAt = Instant.parse(attributes.endsAt),
        zone = runCatching { ZoneId.of(attributes.timeZone) }.getOrDefault(ZoneOffset.UTC),
        type = attributes.eventType,
        address = attributes.physicalLocation.orNull(),
        imageUrl = attributes.imageUrl,
        status = attributes.status,
        cancellationReason = attributes.cancellationReason.orNull(),
        attendance = attributes.attendanceState ?: Attendance.None,
        organizedByMe = attributes.organizedByMe == true,
        joinLink = attributes.visibleVirtualLink.orNull()?.takeIf { it.startsWith("https://") || it.startsWith("http://") },
        group = groups.find { it.id == relationships?.group?.data?.id }?.toGroup(),
    )
}

private fun String?.orNull() = this?.trim()?.ifEmpty { null }
