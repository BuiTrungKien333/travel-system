package com.travel.trip.repository;

import com.travel.trip.entity.TripPlace;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

@Repository
public interface TripPlaceRepository extends JpaRepository<TripPlace, UUID> {
    List<TripPlace> findByTripId(UUID tripId);

    Optional<TripPlace> findByTripIdAndPlaceId(UUID tripId, UUID placeId);

    boolean existsByTripIdAndPlaceId(UUID tripId, UUID placeId);

    @Query("select count(tp) from TripPlace tp where tp.visited = true and tp.trip.deletedAt is null")
    long countCheckIns();

    @Query("""
        select p.name as name, count(distinct t.id) as total
        from TripPlace tp join tp.place p join tp.trip t
        where p.source = 'INTERNAL' and t.deletedAt is null and t.createdAt between :since and :until
        group by p.name
        order by count(distinct t.id) desc, p.name asc
        """)
    List<NamedCount> findTopPlaces(Instant since, Instant until, Pageable pageable);

    @EntityGraph(attributePaths = { "place", "place.province" })
    List<TripPlace> findByTripIdOrderByPlannedOrderAscCreatedAtAscIdAsc(UUID tripId);

    @EntityGraph(attributePaths = { "place", "place.province" })
    List<TripPlace> findByTripIdAndPlaceIdIn(UUID tripId, Collection<UUID> placeIds);
}
