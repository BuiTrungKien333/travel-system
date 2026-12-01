package com.travel.media.repository;

import com.travel.media.entity.Media;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface MediaRepository extends JpaRepository<Media, UUID> {

    Optional<Media> findByMemoryIdAndUploadHash(UUID memoryId, String uploadHash);

    @Query("""
            select photo.id as photoId, m.id as memoryId, m.tripId as tripId, t.destination as destination,
                   p.name as placeName, photo.url as url, m.note as note, m.experiencedAt as experiencedAt
            from Media photo join photo.memory m
            left join Trip t on t.id = m.tripId
            left join Place p on p.id = m.placeId and (p.source = 'INTERNAL' or p.ownerId = m.userId)
            where m.userId = :owner and m.deletedAt is null and photo.mimeType like 'image/%'
              and (m.tripId is null or (t.user.id = m.userId and t.deletedAt is null))
              and (:limitToTripDay = false or (m.tripId = :tripId and m.experiencedAt >= :start and m.experiencedAt < :end))
            order by m.experiencedAt desc nulls last, m.id desc, photo.displayOrder, photo.id
            """)
    List<RecentPhotoRow> findRecentPhotosForHome(UUID owner, boolean limitToTripDay, UUID tripId, Instant start,
                                                 Instant end, Pageable pageable);

    interface RecentPhotoRow {
        UUID getPhotoId();

        UUID getMemoryId();

        UUID getTripId();

        String getDestination();

        String getPlaceName();

        String getUrl();

        String getNote();

        Instant getExperiencedAt();
    }
}
