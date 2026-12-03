package com.travel.planning.retrieval.repository;

import com.travel.planning.retrieval.model.PlaceCandidate;
import com.travel.planning.retrieval.model.ProvinceOption;
import com.travel.planning.retrieval.provider.GeminiEmbeddingClient;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@Profile({ "dev", "rag-demo", "planning-ai" })
public class PlaceRetrievalRepository {
    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate searchJdbc;

    private static final String JOINS = """
            FROM places p
            JOIN place_retrieval_profiles r ON r.place_id = p.id AND r.archived_at IS NULL
            JOIN provinces province ON province.id = p.province_id
            """;

    private static final String DOCUMENT = "(p.name || E'\\n' || r.description || E'\\n' || array_to_string(r.tags, ', '))";
    private static final String HASH = "encode(sha256(convert_to(" + DOCUMENT + ", 'UTF8')), 'hex')";
    private static final String CATALOG = "SELECT p.*, r.* " + JOINS + " WHERE r.approved AND p.source = 'INTERNAL'";

    private static final String EXCLUDE_TAGS = """
             AND NOT EXISTS (
                 SELECT 1 FROM unnest(r.tags) AS candidate_tag(tag)
                 WHERE upper(candidate_tag.tag) IN (:excludedTags)
             )
            """;

    public PlaceRetrievalRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        this.searchJdbc = new NamedParameterJdbcTemplate(jdbc);
    }

    public List<PlaceCandidate> catalog() {
        return jdbc.query(CATALOG + " ORDER BY p.name", this::map);
    }

    public List<PlaceCandidate> catalog(String provinceCode) {
        if (provinceCode == null || provinceCode.isBlank())
            return List.of();

        return jdbc.query(CATALOG + " AND province.code = ? ORDER BY p.name", this::map, provinceCode);
    }

    public List<ProvinceOption> provinces() {
        String sql = "SELECT code, name FROM provinces WHERE code ~ '^[0-9]{2}$' ORDER BY name, code";
        return jdbc.query(sql, (rs, row) -> new ProvinceOption(rs.getString("code"), rs.getString("name")));
    }

    public String provinceCode(UUID provinceId) {
        if (provinceId == null) return null;
        String sql = "SELECT code FROM provinces WHERE id = ? AND code ~ '^[0-9]{2}$'";
        List<String> codes = jdbc.query(sql, (rs, row) -> rs.getString("code"), provinceId);

        return codes.isEmpty() ? null : codes.getFirst();
    }

    public List<PlaceCandidate> candidates(Collection<UUID> ids) {
        return candidates(ids, null);
    }

    public List<PlaceCandidate> candidates(Collection<UUID> ids, String provinceCode) {
        if (ids.isEmpty()) return List.of();

        boolean hasProvince = provinceCode != null && !provinceCode.isBlank();
        String placeholders = String.join(",", Collections.nCopies(ids.size(), "?"));
        String provinceFilter = hasProvince ? " AND province.code = ?" : "";
        Object[] args = hasProvince ? Stream.concat(Stream.of(provinceCode), ids.stream()).toArray() : ids.toArray();

        String sql = CATALOG + provinceFilter + " AND p.id IN (" + placeholders + ") ORDER BY p.name";
        return jdbc.query(sql, this::map, args);
    }

    public List<UUID> semantic(float[] vector, String model) {
        return semantic(vector, model, null);
    }

    /**
     * Tìm kiếm ngữ nghĩa bằng pgvector cosine distance (<=>), giới hạn 40 ứng viên.
     * Bắt buộc khớp e.model và e.content_hash = HASH để loại bỏ embedding lỗi thời khi mô tả đổi.
     */
    public List<UUID> semantic(float[] vector, String model, String provinceCode) {
        return semantic(vector, model, provinceCode, List.of());
    }

    public List<UUID> semantic(float[] vector, String model, String provinceCode, Collection<String> excludedTags) {
        var parameters = new MapSqlParameterSource("model", model)
            .addValue("vector", GeminiEmbeddingClient.vectorLiteral(vector));
        String filters = searchFilters(provinceCode, excludedTags, parameters);
        String sql = """
                SELECT p.id
                %s
                JOIN place_embeddings e ON e.place_id = p.id
                WHERE r.approved AND p.source = 'INTERNAL' AND e.model = :model AND e.content_hash = %s%s
                ORDER BY e.embedding <=> CAST(:vector AS vector), p.id
                LIMIT 40
                """.formatted(JOINS, HASH, filters);

        return searchJdbc.query(sql, parameters, (rs, row) -> rs.getObject("id", UUID.class));
    }

    public List<UUID> lexical(String query) {
        return lexical(query, null);
    }

    /**
     * Tìm kiếm từ khóa bằng PostgreSQL Full-Text Search (unaccent hỗ trợ tiếng Việt không dấu/có dấu),
     * xếp hạng theo ts_rank giảm dần, giới hạn 40 ứng viên.
     */
    public List<UUID> lexical(String query, String provinceCode) {
        return lexical(query, provinceCode, List.of());
    }

    public List<UUID> lexical(String query, String provinceCode, Collection<String> excludedTags) {
        var parameters = new MapSqlParameterSource("query", query);
        String filters = searchFilters(provinceCode, excludedTags, parameters);
        String textVector = "to_tsvector('simple', unaccent(" + DOCUMENT + "))";
        String textQuery = "websearch_to_tsquery('simple', unaccent(:query))";

        String sql = """
                SELECT p.id
                %s
                WHERE r.approved AND p.source = 'INTERNAL' AND %s @@ %s%s
                ORDER BY ts_rank(%s, %s) DESC, p.id
                LIMIT 40
                """.formatted(JOINS, textVector, textQuery, filters, textVector, textQuery);

        return searchJdbc.query(sql, parameters, (rs, row) -> rs.getObject("id", UUID.class));
    }

    private String searchFilters(String provinceCode, Collection<String> excludedTags, MapSqlParameterSource parameters) {
        StringBuilder filters = new StringBuilder();
        if (provinceCode != null && !provinceCode.isBlank()) {
            filters.append(" AND province.code = :provinceCode");
            parameters.addValue("provinceCode", provinceCode);
        }

        if (!excludedTags.isEmpty()) {
            filters.append(EXCLUDE_TAGS);
            parameters.addValue("excludedTags", excludedTags);
        }
        return filters.toString();
    }

    public boolean indexed(PlaceCandidate place, String model) {
        String sql = "SELECT count(*) FROM place_embeddings WHERE place_id = ? AND model = ? AND content_hash = ?";
        Integer count = jdbc.queryForObject(sql, Integer.class, place.placeId(), model, hash(place));
        return count != null && count > 0;
    }

    // Lưu hoặc cập nhật vector embedding theo cặp (place_id, model) kèm SHA-256 content_hash.
    public boolean saveEmbedding(PlaceCandidate place, String model, float[] vector) {
        String contentHash = hash(place);
        String sql = """
                INSERT INTO place_embeddings(place_id, model, content_hash, embedding)
                SELECT p.id, ?, ?, CAST(? AS vector)
                %s
                WHERE p.id = ? AND r.approved AND p.source = 'INTERNAL' AND %s = ?
                ON CONFLICT (place_id, model) DO UPDATE SET
                    content_hash = EXCLUDED.content_hash,
                    embedding = EXCLUDED.embedding,
                    updated_at = now()
                """.formatted(JOINS, HASH);

        int updated = jdbc.update(sql, model, contentHash, GeminiEmbeddingClient.vectorLiteral(vector), place.placeId(), contentHash);
        return updated > 0;
    }

    public static String hash(PlaceCandidate place) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(place.document().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    private PlaceCandidate map(ResultSet rs, int row) throws SQLException {
        return new PlaceCandidate(rs.getObject("place_id", UUID.class), rs.getString("name"),
            rs.getString("description"), Arrays.asList((String[]) rs.getArray("tags").getArray()),
            rs.getDouble("latitude"), rs.getDouble("longitude"), rs.getString("place_type"),
            rs.getObject("opening_time", LocalTime.class), rs.getObject("closing_time", LocalTime.class),
            rs.getInt("estimated_duration_minutes"), rs.getString("source_url"),
            rs.getObject("reviewed_on", LocalDate.class), rs.getString("verification_scope"),
            rs.getString("coordinates_quality"), rs.getString("hours_quality"), rs.getInt("content_version"));
    }
}
