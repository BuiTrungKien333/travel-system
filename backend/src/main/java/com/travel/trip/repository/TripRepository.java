package com.travel.trip.repository;

import com.travel.trip.entity.Trip;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

@Repository
public interface TripRepository extends JpaRepository<Trip, UUID> {
    Optional<Trip> findByIdAndUserIdAndDeletedAtIsNull(UUID id, UUID userId);



    @Query("""
        select t.startDate as startDate, t.endDate as endDate, t.destinationProvinceId as destinationProvinceId,
               cast(t.status as string) as status
        from Trip t
        where t.id = :id and t.user.id = :userId and t.deletedAt is null
        """)
    Optional<TripSummaryRow> findOwnedTripSummary(UUID id, UUID userId);

    long countByDeletedAtIsNull();

    long countByDeletedAtIsNullAndCreatedAtBetween(Instant since, Instant until);

    @Query("""
        select cast(t.status as string) as name, count(t) as total
        from Trip t
        where t.deletedAt is null
        group by t.status
        order by count(t) desc
        """)
    List<NamedCount> countByStatus();

    @Query("""
        select province.name as name, count(t) as total
        from Trip t join Province province on province.id = t.destinationProvinceId
        where t.deletedAt is null and t.createdAt between :since and :until
        group by province.id, province.name
        order by count(t) desc, province.name asc
        """)
    List<NamedCount> findTopDestinationProvinces(Instant since, Instant until, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from Trip t where t.id = :id and t.user.id = :userId and t.deletedAt is null")
    Optional<Trip> lockOwnedTrip(UUID id, UUID userId);

    interface TripSummaryRow {
        LocalDate getStartDate();
        LocalDate getEndDate();
        UUID getDestinationProvinceId();
        String getStatus();
    }
}
