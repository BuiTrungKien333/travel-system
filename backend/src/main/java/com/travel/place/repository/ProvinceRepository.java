package com.travel.place.repository;

import com.travel.place.entity.Province;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

@Repository
public interface ProvinceRepository extends JpaRepository<Province, UUID> {
    Optional<Province> findByCode(String code);

    @Query("""
        select p from Province p
        where length(p.code) = 2 and cast(function('translate', p.code, '0123456789', '') as string) = ''
        order by p.name, p.code
        """)
    List<Province> findOfficialProvinces();
}
