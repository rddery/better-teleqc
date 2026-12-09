package ca.betterteleqc.tv.core.network.applicaster

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/*
 * Wire format of the Applicaster "v1" feeds (api.pc-cms.tele.quebec/api/applicaster/v1/tv/…), as captured in
 * core/network/src/test/resources/fixtures/applicaster. Every field is optional: the mappers decide what is
 * required. Entry lists use SkippingListSerializer, so one malformed entry drops that card, not the screen.
 */

/** A feed: a rail, a grid page, a product block, a schedule… [E] is the entry shape of that route. */
@Serializable
data class FeedDto<E>(
    val id: String? = null,
    val title: String? = null,
    val type: TypeDto? = null,
    /** Next page of a paginated grid (`…?limit=20&page=2`); absent on the last page and on other feeds. */
    val next: String? = null,
    val extensions: FeedExtensionsDto? = null,
    @SerialName("media_group") val mediaGroup: List<MediaGroupDto> = emptyList(),
    @Serializable(with = SkippingListSerializer::class) val entry: List<E> = emptyList(),
)

@Serializable
data class TypeDto(
    val value: String? = null,
)

@Serializable
data class FeedExtensionsDto(
    @SerialName("affiliate_label") val affiliateLabel: String? = null,
)

/** Entry of a page (`pages/home`, `pages/parcourir`, `pages/showcase`): a block to fetch and how to draw it. */
@Serializable
data class BlockRefDto(
    @SerialName("feed_url") val feedUrl: String? = null,
    @SerialName("preset_name") val presetName: String? = null,
)

@Serializable
data class MediaGroupDto(
    val type: String? = null,
    @SerialName("media_item") val mediaItem: List<MediaItemDto> = emptyList(),
)

/** `key` is `image_{ratio}_{W}x{H}`, `image`, `logo`, `brand_logo`, `play_icon` or `affiliate_image_{W}x{H}`. */
@Serializable
data class MediaItemDto(
    val key: String? = null,
    val src: String? = null,
)

/** Content entry: `serie`, `produitunique`, `video`, `collection`, `section`, `saison`, `onglet-section`… */
@Serializable
data class EntryDto(
    val id: String? = null,
    val title: String? = null,
    val summary: String? = null,
    val type: TypeDto? = null,
    val live: Boolean? = null,
    @SerialName("media_group") val mediaGroup: List<MediaGroupDto> = emptyList(),
    val extensions: EntryExtensionsDto = EntryExtensionsDto(),
)

@Serializable
data class EntryExtensionsDto(
    val slug: String? = null,
    @SerialName("root_product_slug") val rootProductSlug: String? = null,
    val brightcove: BrightcoveRefDto? = null,
    @SerialName("season_number") val seasonNumber: Int? = null,
    @SerialName("episode_number") val episodeNumber: Int? = null,
    @SerialName("episode_title") val episodeTitle: String? = null,
    @SerialName("season_count") val seasonCount: Int? = null,
    /** Seconds. */
    val duration: Long? = null,
    @SerialName("secondary_title") val secondaryTitle: String? = null,
    /** Display title override (e.g. "Curieux Bégin des Fêtes" on a hero), else null. */
    val title: String? = null,
    val genres: List<String> = emptyList(),
    val rating: String? = null,
    @SerialName("rating_icon_url") val ratingIconUrl: String? = null,
    @SerialName("subtitle_icon_url") val subtitleIconUrl: String? = null,
    @SerialName("production_year") val productionYear: Int? = null,
    @SerialName("promotional_label") val promotionalLabel: String? = null,
    @SerialName("additional_label") val additionalLabel: String? = null,
    @SerialName("play_label") val playLabel: String? = null,
    @SerialName("border_color") val borderColor: String? = null,
    /** Button text on a featured collection banner ("Découvrir la collection"). */
    @SerialName("boutondetails") val detailsButtonLabel: String? = null,
    @SerialName("play_next_feed_url") val playNextFeedUrl: String? = null,
    @SerialName("trailer_feed_url") val trailerFeedUrl: String? = null,
    @SerialName("chapter_markers") val chapterMarkers: ChapterMarkersDto? = null,
    // Live schedule (schedule/{channel}).
    @SerialName("starts_at") val startsAt: String? = null,
    @SerialName("content_title") val contentTitle: String? = null,
    @SerialName("upnext_content_title") val upNextContentTitle: String? = null,
    @SerialName("upnext_episode_title") val upNextEpisodeTitle: String? = null,
    @SerialName("upnext_starts_at") val upNextStartsAt: String? = null,
    @SerialName("upnext_root_product_slug") val upNextRootProductSlug: String? = null,
    @SerialName("upnext_season_number") val upNextSeasonNumber: Int? = null,
    @SerialName("upnext_episode_number") val upNextEpisodeNumber: Int? = null,
    @SerialName("upnext_rating_icon_url") val upNextRatingIconUrl: String? = null,
)

@Serializable
data class BrightcoveRefDto(
    @SerialName("video_id") val videoId: String? = null,
    @SerialName("ad_config_id") val adConfigId: String? = null,
)

@Serializable
data class ChapterMarkersDto(
    val chapters: List<ChapterDto> = emptyList(),
)

/** `start_time`/`end_time` are `MM:SS` or `H:MM:SS`. The play-next chapter has id `play_next`. */
@Serializable
data class ChapterDto(
    val id: String? = null,
    val title: String? = null,
    @SerialName("start_time") val startTime: String? = null,
    @SerialName("end_time") val endTime: String? = null,
    val actions: List<ChapterActionDto> = emptyList(),
)

@Serializable
data class ChapterActionDto(
    val type: String? = null,
)

/**
 * Entry of `pages/product/informations` (`type: product_additional_information`). Its fields differ in type
 * from content entries (`genres` and `production_year` are display strings such as "Genre : Compétition"),
 * hence a separate DTO.
 */
@Serializable
data class InformationEntryDto(
    val id: String? = null,
    val title: String? = null,
    val summary: String? = null,
    val type: TypeDto? = null,
    val extensions: InformationExtensionsDto = InformationExtensionsDto(),
)

@Serializable
data class InformationExtensionsDto(
    /** `SEASON` (series) or `MOVIE`. */
    @SerialName("product_type") val productType: String? = null,
    val actors: String? = null,
    val directors: String? = null,
    val hosts: String? = null,
    val producers: String? = null,
    val screenwriters: String? = null,
    @SerialName("production_company") val productionCompany: String? = null,
    @SerialName("production_country") val productionCountry: String? = null,
    @SerialName("production_year") val productionYear: String? = null,
    val genres: String? = null,
    val themes: String? = null,
    val target: String? = null,
    val rating: String? = null,
    @SerialName("advice_supplements") val adviceSupplements: String? = null,
    @SerialName("available_subtitle_languages_for_vod") val subtitleLanguages: String? = null,
    @SerialName("video_description_available_for_vod") val describedVideoAvailable: Boolean? = null,
)
