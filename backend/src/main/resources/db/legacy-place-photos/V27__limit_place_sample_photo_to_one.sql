UPDATE places
SET sample_photo_urls = CASE
    WHEN cardinality(sample_photo_urls) > 0 THEN ARRAY[sample_photo_urls[1]]
    ELSE '{}'::TEXT[]
END;

ALTER TABLE places
    DROP CONSTRAINT ck_places_sample_photo_urls_count,
    ADD CONSTRAINT ck_places_sample_photo_urls_count
        CHECK (cardinality(sample_photo_urls) <= 1);
