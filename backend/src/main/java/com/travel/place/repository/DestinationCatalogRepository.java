package com.travel.place.repository;

import com.travel.place.dto.DestinationPage.Option;
import com.travel.place.entity.Province;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

/**
 * Read only bounded Province projections; no provider lookup, extension, or entity graph.
 */
@Repository
@RequiredArgsConstructor
public class DestinationCatalogRepository {
    private final EntityManager entities;
    private static final String ACCENTS = "àáạảãâầấậẩẫăằắặẳẵèéẹẻẽêềếệểễìíịỉĩòóọỏõôồốộổỗơờớợởỡùúụủũưừứựửữỳýỵỷỹđ";
    private static final String FOLDED = fold(ACCENTS);
    private static final String FILTER = """
            where cast(function('translate', lower(p.name), :accents, :folded) as string) like :pattern escape '!'
               or lower(p.code) like :pattern escape '!'
            """;

    public record Search(String pattern) {
    }

    public Search search(String query) {
        if (query.isEmpty()) return new Search(null);
        return new Search("%" + fold(query).replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%");
    }

    public long count(Search search) {
        return query("select count(p) from Province p ", "", Long.class, search).getSingleResult();
    }

    public List<Option> page(Search search, int size, long offset) {
        if (offset > Integer.MAX_VALUE) return List.of();
        return query("select p from Province p ", "order by p.code, p.id", Province.class, search)
                .setFirstResult((int) offset).setMaxResults(size).getResultList().stream()
                .map(p -> new Option(p.getId(), p.getCode(), p.getName())).toList();
    }

    private <T> TypedQuery<T> query(String base, String order, Class<T> type, Search search) {
        if (search.pattern() == null) return entities.createQuery(base + order, type);
        return entities.createQuery(base + FILTER + order, type)
                .setParameter("accents", ACCENTS).setParameter("folded", FOLDED).setParameter("pattern", search.pattern());
    }

    private static String fold(String value) {
        return Normalizer.normalize(value.toLowerCase(Locale.ROOT), Normalizer.Form.NFD).replaceAll("\\p{M}+", "")
                .replace('đ', 'd');
    }
}
